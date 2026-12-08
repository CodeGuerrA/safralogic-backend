package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * O texto de cada página com o glifo de cada caractere: o detector acha o trecho no texto, e a posição do glifo diz
 * onde pintar a caixa. O texto sai das próprias posições (não da palavra já normalizada pelo PDFBox) para o índice
 * do caractere bater sempre com o glifo.
 */
final class PageTextCollector extends PDFTextStripper {

    /** Uma página: o texto e, para cada caractere, o glifo dele (nulo nos separadores que o extrator insere). */
    record PageText(int pageIndex, String text, List<TextPosition> glyphs) {

        boolean hasText() {
            return glyphs.stream().anyMatch(glyph -> glyph != null);
        }
    }

    private final List<PageText> pages = new ArrayList<>();
    private StringBuilder text;
    private List<TextPosition> glyphs;

    private PageTextCollector() {
        // Ordem visual: nome e documento partidos em vários operadores do PDF voltam a ficar lado a lado.
        setSortByPosition(true);
    }

    static List<PageText> collect(PDDocument document) throws IOException {
        PageTextCollector collector = new PageTextCollector();
        collector.writeText(document, Writer.nullWriter());
        return collector.pages;
    }

    @Override
    protected void startPage(PDPage page) {
        text = new StringBuilder();
        glyphs = new ArrayList<>();
    }

    @Override
    protected void endPage(PDPage page) {
        pages.add(new PageText(getCurrentPageNo() - 1, text.toString(), Collections.unmodifiableList(glyphs)));
    }

    @Override
    protected void writeString(String ignoredNormalizedText, List<TextPosition> positions) {
        for (TextPosition position : positions) {
            String unicode = position.getUnicode();
            if (unicode == null) {
                continue;
            }
            for (int i = 0; i < unicode.length(); i++) {
                text.append(unicode.charAt(i));
                glyphs.add(position);
            }
        }
    }

    @Override
    protected void writeWordSeparator() {
        separator(' ');
    }

    @Override
    protected void writeLineSeparator() {
        separator('\n');
    }

    private void separator(char separator) {
        text.append(separator);
        glyphs.add(null);
    }
}
