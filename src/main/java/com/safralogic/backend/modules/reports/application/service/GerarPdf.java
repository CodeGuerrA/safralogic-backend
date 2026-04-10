package com.safralogic.backend.modules.reports.application.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.api.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class GerarPdf {

    private static final String FONT_REGULAR = "/fonts/LiberationSans-Regular.ttf";
    private static final String FONT_BOLD = "/fonts/LiberationSans-Bold.ttf";

    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float MARGIN = 50f;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float TOP_Y = PAGE_HEIGHT - MARGIN;
    private static final float BOTTOM_Y = MARGIN + 30f;

    private final FarmModuleFacade farmFacade;
    private final FieldModuleFacade fieldFacade;
    private final CycleModuleFacade cycleFacade;
    private final StorageReadPort storageReadPort;

    public GerarPdf(FarmModuleFacade farmFacade, FieldModuleFacade fieldFacade, CycleModuleFacade cycleFacade,
            StorageReadPort storageReadPort) {
        this.farmFacade = farmFacade;
        this.fieldFacade = fieldFacade;
        this.cycleFacade = cycleFacade;
        this.storageReadPort = storageReadPort;
    }

    // -------------------------------------------------------------------------
    // Página de teste
    // -------------------------------------------------------------------------

    public byte[] gerarPdfExemplo() throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PDType0Font.load(document, getClass().getResourceAsStream(FONT_BOLD));
            PDType0Font regular = PDType0Font.load(document, getClass().getResourceAsStream(FONT_REGULAR));
            PageWriter pw = new PageWriter(document, bold, regular);

            pw.writeTitle("Relatório de Teste", 20);
            pw.writeLine("Este é um PDF de teste gerado pelo SafraLogic.", 12, regular);

            pw.finish();
            document.save(baos);
            return baos.toByteArray();
        }
    }

    // -------------------------------------------------------------------------
    // Relatório com dados reais (sem IA)
    // -------------------------------------------------------------------------

    public byte[] gerarPdfRelatorio(ReportRequestDTO request, String userId) throws IOException {
        Farm farm = farmFacade.findFarmById(request.getFarmId(), userId);
        Cycle cycle = cycleFacade.findById(request.getCycleId());
        List<Field> fields = request.getFieldIds().stream()
                .map(id -> fieldFacade.findFieldById(id, userId))
                .toList();

        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PDType0Font.load(document, getClass().getResourceAsStream(FONT_BOLD));
            PDType0Font regular = PDType0Font.load(document, getClass().getResourceAsStream(FONT_REGULAR));
            PageWriter pw = new PageWriter(document, bold, regular);

            pw.writeTitle("Relatório de Safra", 20);
            pw.writeSpacing(6);
            pw.writeLine("Fazenda: " + farm.getName() + " (" + farm.getCity() + "/" + farm.getState() + ")", 12, regular);
            pw.writeLine("Ciclo/Safra: " + cycle.getName() + " [" + cycle.getCulture() + "]", 12, regular);
            pw.writeSpacing(10);
            pw.writeLine("Talhões:", 12, bold);

            for (Field field : fields) {
                pw.writeLine("  • " + field.getIdentification() + " (" + field.getArea() + " ha)", 11, regular);
            }

            pw.finish();
            document.save(baos);
            return baos.toByteArray();
        }
    }

    // -------------------------------------------------------------------------
    // Relatório com síntese da IA
    // -------------------------------------------------------------------------

    public byte[] gerarPdfRelatorioAi(ReportRequestDTO request, AiReportResponseDTO aiData, String userId)
            throws IOException {
        Farm farm = farmFacade.findFarmById(request.getFarmId(), userId);
        Cycle cycle = cycleFacade.findById(request.getCycleId());
        List<Field> fields = request.getFieldIds().stream()
                .map(id -> fieldFacade.findFieldById(id, userId))
                .toList();

        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PDType0Font.load(document, getClass().getResourceAsStream(FONT_BOLD));
            PDType0Font regular = PDType0Font.load(document, getClass().getResourceAsStream(FONT_REGULAR));
            PageWriter pw = new PageWriter(document, bold, regular);

            // Cabeçalho
            pw.writeTitle("Relatório Agronômico", 22);
            pw.writeSpacing(4);
            pw.writeLine("Fazenda: " + farm.getName() + " (" + farm.getCity() + "/" + farm.getState() + ")", 12, bold);
            pw.writeLine("Ciclo/Safra: " + cycle.getName() + " [" + cycle.getCulture() + "]", 12, regular);

            String fieldNames = fields.stream().map(Field::getIdentification).reduce((a, b) -> a + ", " + b).orElse("-");
            pw.writeLine("Talhões: " + fieldNames, 11, regular);

            String geradoEm = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            pw.writeLine("Gerado em: " + geradoEm, 10, regular);
            pw.writeDivider();

            // Seções da IA
            pw.writeSection("Resumo da Propriedade", aiData.getFarmSummary());
            pw.writeSection("Análise do Ciclo", aiData.getCycleAnalysis());
            pw.writeSection("Destaques das Visitas Técnicas", aiData.getVisitHighlights());

            // Fotos inline após as visitas técnicas
            List<String> imagePaths = aiData.getImagePaths();
            if (imagePaths != null && !imagePaths.isEmpty()) {
                pw.writeSpacing(6);
                for (String objectKey : imagePaths) {
                    try (InputStream imageStream = storageReadPort.getObject(objectKey)) {
                        PDImageXObject image = PDImageXObject.createFromByteArray(
                                document, imageStream.readAllBytes(), objectKey);

                        float maxW = CONTENT_WIDTH;
                        float maxH = 300f;
                        float scale = Math.min(maxW / image.getWidth(), maxH / image.getHeight());
                        pw.writeImage(document, image, image.getWidth() * scale, image.getHeight() * scale);
                        pw.writeSpacing(8);
                    } catch (Exception e) {
                        log.warn("Não foi possível embutir imagem no PDF: objectKey={}, erro={}", objectKey, e.getMessage());
                    }
                }
            }

            pw.writeSection("Insights de Operações", aiData.getOperationInsights());
            pw.writeSection("Recomendações", aiData.getRecommendations());

            pw.finish();
            document.save(baos);
            return baos.toByteArray();
        }
    }

    // =========================================================================
    // Helper de renderização com paginação automática
    // =========================================================================

    private static class PageWriter {

        private final PDDocument document;
        private final PDType0Font bold;
        private final PDType0Font regular;

        private PDPage currentPage;
        private PDPageContentStream stream;
        private float y;

        PageWriter(PDDocument document, PDType0Font bold, PDType0Font regular) throws IOException {
            this.document = document;
            this.bold = bold;
            this.regular = regular;
            newPage();
        }

        // ── Primitivas de página ──────────────────────────────────────────────

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            currentPage = new PDPage(PDRectangle.A4);
            document.addPage(currentPage);
            stream = new PDPageContentStream(document, currentPage);
            y = TOP_Y;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < BOTTOM_Y) {
                newPage();
            }
        }

        void finish() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        // ── Utilitários de texto ──────────────────────────────────────────────

        private List<String> wrapText(String text, PDType0Font font, float fontSize) throws IOException {
            List<String> lines = new ArrayList<>();
            if (text == null || text.isBlank()) return lines;

            float scale = fontSize / 1000f;
            String[] words = text.split(" ");
            StringBuilder current = new StringBuilder();

            for (String word : words) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                float width = font.getStringWidth(candidate) * scale;
                if (width > CONTENT_WIDTH && !current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
            }
            if (!current.isEmpty()) lines.add(current.toString());
            return lines;
        }

        // ── API pública ───────────────────────────────────────────────────────

        void writeTitle(String text, float fontSize) throws IOException {
            float lineHeight = fontSize * 1.3f;
            ensureSpace(lineHeight + 4);
            stream.beginText();
            stream.setFont(bold, fontSize);
            stream.newLineAtOffset(MARGIN, y);
            stream.showText(text);
            stream.endText();
            y -= lineHeight;
        }

        void writeLine(String text, float fontSize, PDType0Font font) throws IOException {
            List<String> wrapped = wrapText(text, font, fontSize);
            float lineHeight = fontSize * 1.4f;

            for (String line : wrapped) {
                ensureSpace(lineHeight);
                stream.beginText();
                stream.setFont(font, fontSize);
                stream.newLineAtOffset(MARGIN, y);
                stream.showText(line);
                stream.endText();
                y -= lineHeight;
            }
        }

        void writeSpacing(float pts) throws IOException {
            y -= pts;
        }

        void writeDivider() throws IOException {
            float lineY = y - 4;
            ensureSpace(12);
            stream.setLineWidth(0.5f);
            stream.moveTo(MARGIN, lineY);
            stream.lineTo(PAGE_WIDTH - MARGIN, lineY);
            stream.stroke();
            y = lineY - 10;
        }

        void writeSection(String title, String body) throws IOException {
            if (body == null || body.isBlank()) return;

            writeSpacing(8);
            ensureSpace(20);
            writeLine(title, 13, bold);
            writeSpacing(2);
            writeLine(body, 10, regular);
        }

        void writeImage(PDDocument doc, PDImageXObject image, float drawW, float drawH) throws IOException {
            ensureSpace(drawH + 8);
            float x = MARGIN + (CONTENT_WIDTH - drawW) / 2f; // centraliza
            stream.drawImage(image, x, y - drawH, drawW, drawH);
            y -= drawH;
        }
    }
}
