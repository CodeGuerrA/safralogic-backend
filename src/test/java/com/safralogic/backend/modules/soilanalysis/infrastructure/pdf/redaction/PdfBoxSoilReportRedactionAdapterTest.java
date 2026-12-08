package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.util.Matrix;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.safralogic.backend.modules.producer.application.validator.DocumentNumberValidator;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PersonalDataKind;
import com.safralogic.backend.modules.soilanalysis.domain.exception.PersonalDataLeakException;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.model.RedactedSoilReport;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;

import jakarta.validation.Validation;

/**
 * A redação de verdade sobre PDFs montados no teste: o que se prova é o arquivo que sai (texto extraído, metadados e
 * pixels), não as chamadas internas. A caixa preta por cima do texto não basta, o texto tem que deixar de existir.
 */
class PdfBoxSoilReportRedactionAdapterTest {

    private static final String CPF = "529.982.247-25";
    private static final PDType1Font HELVETICA = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final float DPI = 200f;

    private final PdfBoxSoilReportRedactionAdapter adapter = new PdfBoxSoilReportRedactionAdapter(new PdfNormalizer(),
            new PersonalDataDetector(new DocumentNumberValidator(
                    Validation.buildDefaultValidatorFactory().getValidator())));

    /** Uma linha de texto por página, na posição dada; rotação da página e do texto opcionais. */
    private record Line(String text, float x, float y, int pageRotation, boolean verticalText, PDRectangle cropBox) {
        static Line of(String text) {
            return new Line(text, 72, 700, 0, false, null);
        }
    }

    private static byte[] pdf(Line... lines) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (Line line : lines) {
                PDPage page = new PDPage(PDRectangle.A4);
                page.setRotation(line.pageRotation());
                if (line.cropBox() != null) {
                    page.setCropBox(line.cropBox());
                }
                doc.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                    content.beginText();
                    content.setFont(HELVETICA, 14);
                    if (line.verticalText()) {
                        content.setTextMatrix(Matrix.getRotateInstance(Math.PI / 2, line.x(), line.y()));
                    } else {
                        content.newLineAtOffset(line.x(), line.y());
                    }
                    content.showText(line.text());
                    content.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static String pageText(byte[] pdf, int pageNumber) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(pageNumber);
            stripper.setEndPage(pageNumber);
            return stripper.getText(doc);
        }
    }

    @Test
    void redact_pageWithCpfAndKnownName_losesTheTextAndThePageWithoutFindingKeepsIt() throws IOException {
        byte[] original = pdf(Line.of("Produtor: Jose Pereira CPF " + CPF), Line.of("pH 5,4 P 7,8 K 236"));

        RedactedSoilReport result = adapter.redact(original,
                PersonalDataTerms.of(List.of("José Pereira da Silva"), List.of()));

        assertThat(pageText(result.pdf(), 1)).doesNotContain(CPF).doesNotContain("52998224725")
                .doesNotContainIgnoringCase("pereira");
        assertThat(pageText(result.pdf(), 2)).contains("pH 5,4 P 7,8 K 236");
        assertThat(result.redactedPages()).containsExactly(1);
        assertThat(result.findingsByKind()).containsEntry(PersonalDataKind.CPF, 1)
                .containsEntry(PersonalDataKind.KNOWN_TERM, 1);
        assertThat(result.pageCount()).isEqualTo(2);
    }

    @Test
    void redact_removesDocumentInfoAndXmpMetadata() throws IOException {
        byte[] original;
        try (PDDocument doc = Loader.loadPDF(pdf(Line.of("pH 5,4")));
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDDocumentInformation info = new PDDocumentInformation();
            info.setAuthor("Maria Produtora");
            info.setTitle("Laudo da Fazenda Boa Vista");
            doc.setDocumentInformation(info);
            PDMetadata xmp = new PDMetadata(doc);
            xmp.importXMPMetadata("<x:xmpmeta xmlns:x='adobe:ns:meta/'>Maria</x:xmpmeta>".getBytes());
            doc.getDocumentCatalog().setMetadata(xmp);
            doc.getPage(0).setMetadata(new PDMetadata(doc));
            doc.save(out);
            original = out.toByteArray();
        }

        RedactedSoilReport result = adapter.redact(original, PersonalDataTerms.none());

        try (PDDocument doc = Loader.loadPDF(result.pdf())) {
            assertThat(doc.getDocumentInformation().getCOSObject().keySet()).isEmpty();
            assertThat(doc.getDocumentCatalog().getMetadata()).isNull();
            assertThat(doc.getPage(0).getMetadata()).isNull();
        }
        assertThat(pageText(result.pdf(), 1)).contains("pH 5,4");
        assertThat(result.redactedPages()).isEmpty();
    }

    /*
     * A caixa tem que cair em cima da tinta do documento em qualquer giro de página: na página só há o CPF, então
     * todo pixel escuro da página original é dele e tem que sair preto na página trocada por imagem.
     */
    @ParameterizedTest
    @ValueSource(ints = { 0, 90, 180, 270 })
    void redact_blackBoxCoversEveryInkPixelOfTheFinding_inAnyPageRotation(int rotation) throws IOException {
        byte[] original = pdf(new Line(CPF, 200, 400, rotation, false, null));

        assertInkCovered(original, adapter.redact(original, PersonalDataTerms.none()).pdf());
    }

    @Test
    void redact_blackBoxCoversTheFinding_withVerticalTextAndShiftedCropBox() throws IOException {
        byte[] original = pdf(new Line(CPF, 300, 300, 0, true, new PDRectangle(50, 80, 450, 600)));

        assertInkCovered(original, adapter.redact(original, PersonalDataTerms.none()).pdf());
    }

    private static void assertInkCovered(byte[] original, byte[] redacted) throws IOException {
        BufferedImage before = render(original);
        BufferedImage after = render(redacted);
        int width = Math.min(before.getWidth(), after.getWidth());
        int height = Math.min(before.getHeight(), after.getHeight());
        int ink = 0;
        Rectangle uncoveredArea = null;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (luminance(before.getRGB(x, y)) < 128) {
                    ink++;
                    if (luminance(after.getRGB(x, y)) > 40) {
                        uncoveredArea = grow(uncoveredArea, x, y);
                    }
                }
            }
        }
        assertThat(ink).as("a página de teste tem tinta").isGreaterThan(100);
        assertThat(uncoveredArea).as("área de tinta do achado sem a caixa por cima").isNull();
    }

    private static Rectangle grow(Rectangle area, int x, int y) {
        Rectangle pixel = new Rectangle(x, y, 1, 1);
        if (area == null) {
            return pixel;
        }
        area.add(pixel);
        return area;
    }

    private static BufferedImage render(byte[] pdf) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            return new PDFRenderer(doc).renderImageWithDPI(0, DPI, ImageType.RGB);
        }
    }

    private static int luminance(int rgb) {
        Color color = new Color(rgb);
        return (color.getRed() * 299 + color.getGreen() * 587 + color.getBlue() * 114) / 1000;
    }

    @Test
    void redact_scannedPageWithoutText_goesAsItIsAndIsReported() throws IOException {
        byte[] original;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            BufferedImage scan = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
            PDImageXObject image = LosslessFactory.createFromImage(doc, scan);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.drawImage(image, 50, 50, 200, 100);
            }
            doc.save(out);
            original = out.toByteArray();
        }

        RedactedSoilReport result = adapter.redact(original, PersonalDataTerms.none());

        assertThat(result.pagesWithoutText()).containsExactly(1);
        assertThat(result.redactedPages()).isEmpty();
        assertThat(result.pageCount()).isEqualTo(1);
    }

    @Test
    void verifyClean_pdfThatStillCarriesACpf_failsWithoutTheValueInTheMessage() throws IOException {
        byte[] leaking = pdf(Line.of("CPF " + CPF));

        assertThatThrownBy(() -> adapter.verifyClean(leaking, PersonalDataTerms.none()))
                .isInstanceOf(PersonalDataLeakException.class)
                .hasMessageContaining("CPF")
                .hasMessageNotContaining(CPF)
                .hasMessageNotContaining("52998224725");
    }

    /** Cada página com achado vira imagem a 200 DPI: sem teto, um PDF de 15 MB com milhares de páginas esgota a memória. */
    @Test
    void redact_moreThanTheReadingCapOfPages_isRefusedBeforeRendering() throws IOException {
        Line[] lines = new Line[PdfBoxSoilReportRedactionAdapter.MAX_PAGES + 1];
        Arrays.fill(lines, Line.of("Contato: maria.souza@exemplo.com.br"));

        assertThatThrownBy(() -> adapter.redact(pdf(lines), PersonalDataTerms.none()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("páginas");
    }

    /** A0 a 200 DPI já passa de 186 MB de imagem; uma caixa de página gigante derruba o processo. */
    @Test
    void redact_pageLargerThanTheSizeCap_isRefusedBeforeRendering() throws IOException {
        byte[] huge;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(3000, 3000));
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(HELVETICA, 14);
                content.newLineAtOffset(72, 2900);
                content.showText("Contato: maria.souza@exemplo.com.br");
                content.endText();
            }
            doc.save(out);
            huge = out.toByteArray();
        }

        assertThatThrownBy(() -> adapter.redact(huge, PersonalDataTerms.none()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tamanho");
    }

    /**
     * O renderizador arredonda cada lado para no mínimo 1 pixel: uma página muito larga e quase sem altura tem área
     * pequena, mas vira 1,9 bilhão x 1 pixel (mais de 5 GB). Sem texto, para a prova não chegar a renderizar.
     */
    @Test
    void redact_pageWithTinyHeightAndHugeWidth_isRefusedBeforeRendering() throws IOException {
        byte[] thin;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage(new PDRectangle(7.0e8f, 1.0e-4f)));
            doc.save(out);
            thin = out.toByteArray();
        }

        assertThatThrownBy(() -> adapter.redact(thin, PersonalDataTerms.none()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tamanho");
    }

    /** O renderizador ignora o UserUnit: um UserUnit minúsculo não pode esconder uma página de 3000 x 3000 pt. */
    @Test
    void redact_tinyUserUnit_doesNotHideAHugePage() throws IOException {
        byte[] scaled;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(3000, 3000));
            page.setUserUnit(0.001f);
            doc.addPage(page);
            doc.save(out);
            scaled = out.toByteArray();
        }

        assertThatThrownBy(() -> adapter.redact(scaled, PersonalDataTerms.none()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tamanho");
    }

    @Test
    void redact_unreadableFile_isRefused() {
        assertThatThrownBy(() -> adapter.redact("não é PDF".getBytes(), PersonalDataTerms.none()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
