package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.soilanalysis.domain.enums.PersonalDataKind;
import com.safralogic.backend.modules.soilanalysis.domain.exception.PersonalDataLeakException;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.model.RedactedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportRedactionPort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfPageRenderer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction.PageTextCollector.PageText;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Redação do laudo com o PDFBox. A caixa preta desenhada por cima do texto não tira o dado: o texto continua no
 * arquivo e a API da Anthropic extrai o texto de cada página junto com a imagem dela. Por isso a página com achado é
 * renderizada, recebe as caixas na própria imagem e volta como uma página só de imagem; a página sem achado segue
 * com o texto, que é o que a leitura usa melhor.
 *
 * O arquivo de saída é um documento novo, montado por lista de permissão: de cada página passam só o conteúdo, os
 * recursos e as caixas de página. Fica para trás tudo o que pode carregar nome sem aparecer no texto (Info, XMP,
 * marcadores, anexos, árvore de estrutura com texto alternativo, anotações e campos de formulário com assinatura) e
 * a página original trocada, que a árvore de estrutura ou um formulário ainda alcançariam no arquivo antigo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PdfBoxSoilReportRedactionAdapter implements SoilReportRedactionPort {

    /** Resolução da página trocada por imagem: tabela de laudo legível; a API reduz a página a 1.568 tokens visuais. */
    static final float DPI = 200f;

    /** Folga em pontos em volta de cada glifo: o antisserrilhado da borda da letra não pode escapar da caixa. */
    static final double PADDING = 1.0;

    /**
     * Teto de páginas: o mesmo da leitura por imagem ({@link PdfPageRenderer#MAX_PAGINAS}). Cada página com achado vira
     * imagem; sem teto, um PDF de 15 MB com milhares de páginas esgota a memória do processo.
     */
    static final int MAX_PAGES = PdfPageRenderer.MAX_PAGINAS;

    /**
     * Teto de pixels de uma página a {@link #DPI}: perto do A2 (16 Mpx, 48 MB em RGB). Laudo é A4 ou ofício
     * (3,9 a 4,8 Mpx); uma caixa de página gigante, mesmo malformada (PDFBOX-4718), derrubaria o processo.
     */
    static final double MAX_PAGE_PIXELS = 16_000_000;

    private final PdfNormalizer normalizer;
    private final PersonalDataDetector detector;

    /** Uma página do laudo e os glifos dos achados dela. */
    private record PagePlan(int pageIndex, List<TextPosition> coveredGlyphs) {
    }

    @Override
    public RedactedSoilReport redact(byte[] pdfBytes, PersonalDataTerms terms) {
        byte[] normalized = normalizer.normalize(pdfBytes);
        try (PDDocument source = Loader.loadPDF(normalized)) {
            refuseOversized(source);
            Map<PersonalDataKind, Integer> findings = new EnumMap<>(PersonalDataKind.class);
            List<Integer> pagesWithoutText = new ArrayList<>();
            Map<Integer, PagePlan> plans = plan(source, terms, findings, pagesWithoutText);

            byte[] redacted = rebuild(source, plans);
            verifyClean(redacted, terms);

            List<Integer> redactedPages = plans.keySet().stream().map(index -> index + 1).sorted().toList();
            log.info("Laudo protegido para a leitura: {} de {} página(s) viraram imagem com os achados cobertos; "
                    + "achados por tipo: {}", redactedPages.size(), source.getNumberOfPages(), findings);
            if (!pagesWithoutText.isEmpty()) {
                log.warn("Página(s) {} do laudo sem camada de texto (escaneada): sem texto não há como achar dado "
                        + "pessoal nelas, e vão como estão", pagesWithoutText);
            }
            return new RedactedSoilReport(redacted, source.getNumberOfPages(), redactedPages, pagesWithoutText,
                    findings);
        } catch (IOException e) {
            throw new IllegalArgumentException("Não foi possível proteger os dados pessoais do laudo", e);
        }
    }

    /** Recusa, antes de ler o texto e de renderizar, o PDF que custaria memória demais para virar imagem. */
    private static void refuseOversized(PDDocument source) {
        int pages = source.getNumberOfPages();
        if (pages > MAX_PAGES) {
            throw new IllegalArgumentException("O laudo tem " + pages + " páginas; o limite é " + MAX_PAGES + ".");
        }
        double scale = DPI / 72.0;
        for (int index = 0; index < pages; index++) {
            PDPage page = source.getPage(index);
            PDRectangle box = page.getCropBox();
            // O PDFRenderer ignora o UserUnit: um UserUnit menor que 1 não pode encolher a medida; maior que 1 conta,
            // caso uma versão futura passe a aplicá-lo.
            double unit = Math.max(page.getUserUnit(), 1);
            // Como o PDFRenderer mede: cada lado arredondado para baixo e com no mínimo 1 pixel. Pela área sem
            // arredondar, uma página larguíssima e quase sem altura passava e virava bilhões x 1 pixel. Em double,
            // para não estourar; NaN e infinito caem na recusa.
            double pixels = sidePixels(box.getWidth() * unit * scale) * sidePixels(box.getHeight() * unit * scale);
            if (!(pixels <= MAX_PAGE_PIXELS)) {
                throw new IllegalArgumentException("A página " + (index + 1) + " do laudo passa do tamanho máximo "
                        + "(A2); envie o laudo em A4 ou ofício.");
            }
        }
    }

    private static double sidePixels(double side) {
        return Math.max(Math.floor(side), 1);
    }

    /**
     * Confere o arquivo pronto: o texto que sobrou, lido de novo do zero, não pode ter achado nenhum. Se tiver, o
     * laudo não sai (falha segura); a mensagem leva só páginas e tipos.
     */
    void verifyClean(byte[] pdf, PersonalDataTerms terms) {
        Set<Integer> pages = new TreeSet<>();
        Set<PersonalDataKind> kinds = new LinkedHashSet<>();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            for (PageText page : PageTextCollector.collect(document)) {
                for (PersonalDataDetector.Match match : detector.find(page.text(), terms)) {
                    pages.add(page.pageIndex() + 1);
                    kinds.add(match.kind());
                }
            }
        } catch (IOException e) {
            throw new PersonalDataLeakException("Não foi possível conferir o laudo depois da redação: ele não vai "
                    + "para o modelo");
        }
        if (!pages.isEmpty()) {
            throw new PersonalDataLeakException("Sobrou dado pessoal no laudo depois da redação (páginas " + pages
                    + ", tipos " + kinds + "): ele não vai para o modelo");
        }
    }

    private Map<Integer, PagePlan> plan(PDDocument source, PersonalDataTerms terms,
            Map<PersonalDataKind, Integer> findings, List<Integer> pagesWithoutText) throws IOException {
        Map<Integer, PagePlan> plans = new TreeMap<>();
        for (PageText page : PageTextCollector.collect(source)) {
            if (!page.hasText()) {
                pagesWithoutText.add(page.pageIndex() + 1);
                continue;
            }
            List<TextPosition> covered = new ArrayList<>();
            for (PersonalDataDetector.Match match : detector.find(page.text(), terms)) {
                findings.merge(match.kind(), 1, Integer::sum);
                page.glyphs().subList(match.start(), match.end()).stream()
                        .filter(glyph -> glyph != null)
                        .forEach(covered::add);
            }
            if (!covered.isEmpty()) {
                plans.put(page.pageIndex(), new PagePlan(page.pageIndex(), covered));
            }
        }
        return plans;
    }

    private byte[] rebuild(PDDocument source, Map<Integer, PagePlan> plans) throws IOException {
        PDFRenderer renderer = new PDFRenderer(source);
        // Anotação não entra no texto que o detector lê: na imagem ela apareceria sem caixa.
        renderer.setAnnotationsFilter(annotation -> false);
        try (PDDocument target = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int index = 0; index < source.getNumberOfPages(); index++) {
                PDPage page = source.getPage(index);
                PagePlan plan = plans.get(index);
                if (plan == null) {
                    target.addPage(contentOnlyCopy(page));
                } else {
                    target.addPage(imagePage(target, renderer, page, plan));
                }
            }
            target.save(out);
            return out.toByteArray();
        }
    }

    private static PDPage imagePage(PDDocument target, PDFRenderer renderer, PDPage page, PagePlan plan)
            throws IOException {
        BufferedImage image = renderer.renderImageWithDPI(plan.pageIndex(), DPI, ImageType.RGB);
        double scale = DPI / 72.0;
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            for (TextPosition glyph : plan.coveredGlyphs()) {
                Rectangle2D box = GlyphBounds.displayBox(glyph, page);
                graphics.fill(new Rectangle2D.Double((box.getX() - PADDING) * scale, (box.getY() - PADDING) * scale,
                        (box.getWidth() + 2 * PADDING) * scale, (box.getHeight() + 2 * PADDING) * scale));
            }
        } finally {
            graphics.dispose();
        }

        PDRectangle size = new PDRectangle(image.getWidth() * 72f / DPI, image.getHeight() * 72f / DPI);
        PDPage flat = new PDPage(size);
        PDImageXObject picture = LosslessFactory.createFromImage(target, image);
        try (PDPageContentStream content = new PDPageContentStream(target, flat)) {
            content.drawImage(picture, 0, 0, size.getWidth(), size.getHeight());
        }
        return flat;
    }

    /**
     * A página sem achado, só com o que desenha: conteúdo, recursos, caixas, giro e grupo de transparência. Os
     * metadados XMP das imagens e formulários embutidos também saem.
     */
    private static PDPage contentOnlyCopy(PDPage page) throws IOException {
        PDPage copy = new PDPage(page.getMediaBox());
        copy.setCropBox(page.getCropBox());
        copy.setRotation(page.getRotation());
        copy.setUserUnit(page.getUserUnit());
        PDResources resources = page.getResources();
        if (resources != null) {
            removeXObjectMetadata(resources, new HashSet<>());
            copy.setResources(resources);
        }
        copyEntry(page, copy, COSName.CONTENTS);
        copyEntry(page, copy, COSName.GROUP);
        return copy;
    }

    private static void copyEntry(PDPage from, PDPage to, COSName key) {
        COSBase value = from.getCOSObject().getItem(key);
        if (value != null) {
            to.getCOSObject().setItem(key, value);
        }
    }

    private static void removeXObjectMetadata(PDResources resources, Set<COSBase> visited) throws IOException {
        for (COSName name : resources.getXObjectNames()) {
            PDXObject xObject = resources.getXObject(name);
            if (xObject == null || !visited.add(xObject.getCOSObject())) {
                continue;
            }
            xObject.getCOSObject().removeItem(COSName.METADATA);
            if (xObject instanceof PDFormXObject form && form.getResources() != null) {
                removeXObjectMetadata(form.getResources(), visited);
            }
        }
    }
}
