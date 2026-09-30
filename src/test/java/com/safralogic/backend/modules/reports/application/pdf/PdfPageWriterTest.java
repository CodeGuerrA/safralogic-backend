package com.safralogic.backend.modules.reports.application.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** O paginador compartilhado: quebra, página nova, caractere sem glifo e as linhas novas da CALC-11. */
class PdfPageWriterTest {

    private interface Drawing {
        void draw(PdfPageWriter writer, PDType0Font bold, PDType0Font regular) throws Exception;
    }

    private static PDDocument render(Drawing drawing) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType0Font bold = PdfPageWriter.loadBold(document);
            PDType0Font regular = PdfPageWriter.loadRegular(document);
            PdfPageWriter writer = new PdfPageWriter(document, bold, regular);
            drawing.draw(writer, bold, regular);
            writer.finish();
            PdfPageWriter.writeFooters(document, regular, "30/09/2026 10:00");
            document.save(out);
            return Loader.loadPDF(out.toByteArray());
        }
    }

    private static String text(PDDocument document) throws Exception {
        return new PDFTextStripper().getText(document);
    }

    @Test
    void longContent_breaksIntoPages_withFooterOnEach() throws Exception {
        try (PDDocument document = render((writer, bold, regular) -> {
            for (int line = 0; line < 120; line++) {
                writer.writeLine("Linha " + line + " da fita de cálculo", 10, regular, 18f);
            }
        })) {
            assertThat(document.getNumberOfPages()).isGreaterThan(1);
            assertThat(text(document)).contains("Linha 119 da fita de cálculo")
                    .contains("Página 1 de " + document.getNumberOfPages());
        }
    }

    /* Emoji e quebra de linha vindos do usuário não derrubam o documento. */
    @Test
    void charactersWithoutGlyph_becomeQuestionMarks() throws Exception {
        try (PDDocument document = render((writer, bold, regular) ->
                writer.writeRow("Cultura 🌱", "Soja\nsafra 26/27", 170f, 10, bold))) {
            assertThat(text(document)).contains("Cultura ?").contains("Soja").contains("safra 26/27");
        }
    }

    @Test
    void rowAndSignatureLine_writeTheirTexts() throws Exception {
        try (PDDocument document = render((writer, bold, regular) -> {
            writer.writeRow("Dose de calcário a aplicar", "1,10 t/ha", 200f, 11, bold);
            writer.writeSignatureLine("Assinatura do responsável técnico", 260f);
        })) {
            assertThat(text(document)).contains("Dose de calcário a aplicar").contains("1,10 t/ha")
                    .contains("Assinatura do responsável técnico");
        }
    }
}
