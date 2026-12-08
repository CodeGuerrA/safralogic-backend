package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.io.IOException;

import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.pdmodel.font.PDType3Font;
import org.apache.pdfbox.text.TextPosition;

/**
 * A caixa de um glifo na página como ela aparece renderizada (em pontos, origem no canto de cima, já com o giro da
 * página): o mesmo espaço da imagem do {@code PDFRenderer} e do {@code TextPosition.getX()/getY()}.
 *
 * Parte da matriz de renderização do texto ({@code TextPosition.getTextMatrix()}, que já desconta o recorte da
 * página) e da largura do glifo na fonte, como o exemplo {@code DrawPrintTextLocations} do PDFBox. Assim a caixa
 * acompanha texto girado, página girada e recorte deslocado, que as larguras prontas do {@code TextPosition} não
 * acompanham.
 */
final class GlyphBounds {

    /*
     * Altura do glifo em "em": a ascendente da fonte cobre só a maiúscula sem acento (Helvetica: 0,718), e o "É" e o
     * "Ç" passam disso. O piso cobre acento e cedilha sem chegar à linha de cima na entrelinha comum de laudo.
     */
    private static final float MIN_ASCENT = 0.9f;
    private static final float MAX_DESCENT = -0.22f;
    private static final float FALLBACK_ADVANCE = 0.6f;

    private GlyphBounds() {
    }

    static Rectangle2D displayBox(TextPosition glyph, PDPage page) throws IOException {
        PDFont font = glyph.getFont();
        float glyphToText = glyphSpaceToText(font);
        float ascent = MIN_ASCENT;
        float descent = MAX_DESCENT;
        PDFontDescriptor descriptor = font.getFontDescriptor();
        if (descriptor != null) {
            ascent = Math.min(1.2f, Math.max(MIN_ASCENT, descriptor.getAscent() * glyphToText));
            descent = Math.max(-0.4f, Math.min(MAX_DESCENT, descriptor.getDescent() * glyphToText));
        }
        return displayBox(glyph, page, descent, ascent);
    }

    /**
     * A caixa do glifo entre duas alturas dadas em "em" (descent negativo, abaixo da linha de base). A medição de
     * cobertura por engano usa a faixa onde número tem tinta (0 a 0,7), não a caixa cheia.
     */
    static Rectangle2D displayBox(TextPosition glyph, PDPage page, float descent, float ascent) throws IOException {
        Rectangle2D textSpace = new Rectangle2D.Float(0, descent, advance(glyph), ascent - descent);
        AffineTransform toDisplay = userToDisplay(page);
        toDisplay.concatenate(glyph.getTextMatrix().createAffineTransform());
        return toDisplay.createTransformedShape(textSpace).getBounds2D();
    }

    /** O avanço do glifo no espaço de texto, em "em" (a matriz de renderização já multiplica pelo tamanho da fonte). */
    private static float advance(TextPosition glyph) throws IOException {
        PDFont font = glyph.getFont();
        float glyphToText = glyphSpaceToText(font);
        float advance = 0;
        for (int code : glyph.getCharacterCodes()) {
            advance += font.getWidth(code) * glyphToText;
        }
        return advance > 0 ? advance : FALLBACK_ADVANCE * Math.max(1, glyph.getCharacterCodes().length);
    }

    /*
     * Largura (/Widths) e métricas do descritor vêm em milésimos de "em" em toda fonte que não é Type 3 (PDF 32000,
     * 9.2.4). A matriz da fonte não serve para isso: a Helvetica sem fonte embutida é desenhada por uma substituta
     * TrueType de 2.048 unidades, e a matriz dela encolhia a caixa à metade. Só a Type 3 define o próprio espaço.
     */
    private static float glyphSpaceToText(PDFont font) {
        return font instanceof PDType3Font ? font.getFontMatrix().getScaleX() : 0.001f;
    }

    /*
     * Do espaço do usuário (relativo ao recorte, y para cima) para o da página exibida (y para baixo, girada). É a
     * mesma conta do TextPosition.getX()/getY() para cada giro: W e H são o recorte antes de girar.
     */
    private static AffineTransform userToDisplay(PDPage page) {
        PDRectangle crop = page.getCropBox();
        float width = crop.getWidth();
        float height = crop.getHeight();
        return switch (normalizedRotation(page)) {
            case 90 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 180 -> new AffineTransform(-1, 0, 0, 1, width, 0);
            case 270 -> new AffineTransform(0, -1, -1, 0, height, width);
            default -> new AffineTransform(1, 0, 0, -1, 0, height);
        };
    }

    private static int normalizedRotation(PDPage page) {
        return ((page.getRotation() % 360) + 360) % 360;
    }
}
