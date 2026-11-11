package com.safralogic.backend.modules.reports.application.pdf;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/**
 * Escrita de PDF com paginação automática, compartilhada pelos relatórios (visita,
 * safra) e pelo documento do cálculo (CALC-11). Saiu de dentro do ReportPdfBuilder (então GerarPdf) para o
 * segundo documento não copiar a quebra de linha, a paginação e o saneamento de
 * caracteres. Fontes Liberation embutidas (Type0), então acentos saem certos.
 */
public class PdfPageWriter {

    private static final String FONT_REGULAR = "/fonts/LiberationSans-Regular.ttf";
    private static final String FONT_BOLD = "/fonts/LiberationSans-Bold.ttf";

    public static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    public static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    public static final float MARGIN = 50f;
    public static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float TOP_Y = PAGE_HEIGHT - MARGIN;
    private static final float BOTTOM_Y = MARGIN + 30f;

    /** Rodapé: linha e texto ficam abaixo de BOTTOM_Y, fora da área de conteúdo. */
    private static final float FOOTER_LINE_Y = MARGIN + 18f;
    private static final float FOOTER_TEXT_Y = MARGIN + 6f;

    private final PDDocument document;
    private final PDType0Font bold;
    private final PDType0Font regular;

    private PDPage currentPage;
    private PDPageContentStream stream;
    private float y;

    public PdfPageWriter(PDDocument document, PDType0Font bold, PDType0Font regular) throws IOException {
        this.document = document;
        this.bold = bold;
        this.regular = regular;
        newPage();
    }

    public static PDType0Font loadBold(PDDocument document) throws IOException {
        return load(document, FONT_BOLD);
    }

    public static PDType0Font loadRegular(PDDocument document) throws IOException {
        return load(document, FONT_REGULAR);
    }

    private static PDType0Font load(PDDocument document, String resource) throws IOException {
        try (InputStream font = PdfPageWriter.class.getResourceAsStream(resource)) {
            return PDType0Font.load(document, font);
        }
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

    /** Começa página nova se o bloco não couber inteiro (ex.: o bloco de assinatura). */
    public void keepTogether(float height) throws IOException {
        ensureSpace(height);
    }

    public void finish() throws IOException {
        if (stream != null) {
            stream.close();
            stream = null;
        }
    }

    /**
     * Remove o que a fonte não sabe desenhar.
     *
     * {@code showText} estoura com IllegalArgumentException em qualquer
     * caractere sem glifo — não só controle. Foi assim que a síntese da IA
     * derrubou a geração inteira com "No glyph for U+000A" ao devolver um
     * texto com quebra de linha. Vale para o relatório sem IA também: a
     * observação de uma visita digitada com Enter tem o mesmo efeito.
     */
    private String sanitize(String text, PDType0Font font) {
        StringBuilder clean = new StringBuilder(text.length());

        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);

            if (Character.isISOControl(codePoint)) {
                clean.append(' ');
                continue;
            }

            String character = new String(Character.toChars(codePoint));
            try {
                font.getStringWidth(character);
                clean.append(character);
            } catch (Exception e) {
                // Sem glifo na fonte (emoji, símbolo raro): melhor perder o
                // caractere do que perder o documento.
                clean.append('?');
            }
        }
        return clean.toString();
    }

    private List<String> wrapText(String text, PDType0Font font, float fontSize, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank()) return lines;

        float scale = fontSize / 1000f;

        // Quebra de linha do texto de origem vira quebra de parágrafo aqui.
        // Antes ela seguia embutida numa "palavra" e chegava no showText.
        for (String paragraph : text.split("\\R")) {
            String clean = sanitize(paragraph, font).trim();
            if (clean.isEmpty()) {
                continue;
            }

            StringBuilder current = new StringBuilder();
            for (String word : clean.split("\\s+")) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                float width = font.getStringWidth(candidate) * scale;
                if (width > maxWidth && !current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
            }
            if (!current.isEmpty()) lines.add(current.toString());
        }
        return lines;
    }

    public void writeTitle(String text, float fontSize) throws IOException {
        float lineHeight = fontSize * 1.3f;
        ensureSpace(lineHeight + 4);
        stream.beginText();
        stream.setFont(bold, fontSize);
        stream.newLineAtOffset(MARGIN, y);
        // Sanitiza aqui também: writeTitle escreve direto, sem passar pelo
        // wrapText, então um caractere sem glifo estouraria do mesmo jeito.
        stream.showText(sanitize(text, bold));
        stream.endText();
        y -= lineHeight;
    }

    public void writeLine(String text, float fontSize, PDType0Font font) throws IOException {
        writeLine(text, fontSize, font, 0f);
    }

    /** Linha com recuo à esquerda (fita de cálculo): a quebra respeita a largura que sobra. */
    public void writeLine(String text, float fontSize, PDType0Font font, float indent) throws IOException {
        List<String> wrapped = wrapText(text, font, fontSize, CONTENT_WIDTH - indent);
        float lineHeight = fontSize * 1.4f;

        for (String line : wrapped) {
            ensureSpace(lineHeight);
            stream.beginText();
            stream.setFont(font, fontSize);
            stream.newLineAtOffset(MARGIN + indent, y);
            stream.showText(line);
            stream.endText();
            y -= lineHeight;
        }
    }

    /**
     * Rótulo à esquerda e valor à direita, cada um quebrado na sua coluna; a linha
     * ocupa a altura da coluna mais alta e nunca é partida entre páginas.
     */
    public void writeRow(String label, String value, float labelWidth, float fontSize, PDType0Font valueFont)
            throws IOException {
        float gap = 8f;
        List<String> left = wrapText(label, regular, fontSize, labelWidth - gap);
        List<String> right = wrapText(value, valueFont, fontSize, CONTENT_WIDTH - labelWidth);
        float lineHeight = fontSize * 1.4f;
        int rows = Math.max(Math.max(left.size(), right.size()), 1);
        ensureSpace(rows * lineHeight);
        for (int row = 0; row < rows; row++) {
            if (row < left.size()) {
                showAt(left.get(row), regular, fontSize, MARGIN);
            }
            if (row < right.size()) {
                showAt(right.get(row), valueFont, fontSize, MARGIN + labelWidth);
            }
            y -= lineHeight;
        }
    }

    private void showAt(String text, PDType0Font font, float fontSize, float x) throws IOException {
        stream.beginText();
        stream.setFont(font, fontSize);
        stream.newLineAtOffset(x, y);
        stream.showText(text);
        stream.endText();
    }

    /** Linha para assinar ou preencher à mão, com o que vai nela escrito embaixo. */
    public void writeSignatureLine(String caption, float width) throws IOException {
        float fontSize = 9f;
        ensureSpace(34);
        y -= 22;
        stream.setLineWidth(0.6f);
        stream.moveTo(MARGIN, y);
        stream.lineTo(MARGIN + width, y);
        stream.stroke();
        y -= fontSize * 1.3f;
        showAt(sanitize(caption, regular), regular, fontSize, MARGIN);
        y -= 4;
    }

    public void writeSpacing(float pts) throws IOException {
        y -= pts;
    }

    public void writeDivider() throws IOException {
        float lineY = y - 4;
        ensureSpace(12);
        stream.setLineWidth(0.5f);
        stream.moveTo(MARGIN, lineY);
        stream.lineTo(PAGE_WIDTH - MARGIN, lineY);
        stream.stroke();
        y = lineY - 10;
    }

    public void writeSection(String title, String body) throws IOException {
        if (body == null || body.isBlank()) return;

        writeSpacing(8);
        ensureSpace(20);
        writeLine(title, 13, bold);
        writeSpacing(2);
        writeLine(body, 10, regular);
    }

    public void writeImage(PDDocument doc, PDImageXObject image, float drawW, float drawH) throws IOException {
        ensureSpace(drawH + 8);
        float x = MARGIN + (CONTENT_WIDTH - drawW) / 2f; // centraliza
        stream.drawImage(image, x, y - drawH, drawW, drawH);
        y -= drawH;
    }

    /**
     * Rodapé com "Página X de N", escrito só depois que o documento fecha — o
     * total de páginas não existe antes disso. AppendMode.APPEND com resetContext
     * isola o rodapé do estado gráfico deixado pelo conteúdo da página.
     */
    public static void writeFooters(PDDocument document, PDType0Font regular, String generatedAt) throws IOException {
        int totalPages = document.getNumberOfPages();

        for (int index = 0; index < totalPages; index++) {
            PDPage page = document.getPage(index);

            try (PDPageContentStream footer = new PDPageContentStream(
                    document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {

                footer.setLineWidth(0.5f);
                footer.moveTo(MARGIN, FOOTER_LINE_Y);
                footer.lineTo(PAGE_WIDTH - MARGIN, FOOTER_LINE_Y);
                footer.stroke();

                footer.beginText();
                footer.setFont(regular, 8);
                footer.newLineAtOffset(MARGIN, FOOTER_TEXT_Y);
                footer.showText("SafraLogic · Documento gerado em " + generatedAt);
                footer.endText();

                String pageLabel = "Página " + (index + 1) + " de " + totalPages;
                float labelWidth = regular.getStringWidth(pageLabel) / 1000f * 8f;

                footer.beginText();
                footer.setFont(regular, 8);
                footer.newLineAtOffset(PAGE_WIDTH - MARGIN - labelWidth, FOOTER_TEXT_Y);
                footer.showText(pageLabel);
                footer.endText();
            }
        }
    }
}
