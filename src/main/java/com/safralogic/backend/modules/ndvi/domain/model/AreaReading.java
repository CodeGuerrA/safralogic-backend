package com.safralogic.backend.modules.ndvi.domain.model;

/**
 * O que o satélite leu dentro do quadrado numa cena: as médias das bandas só dos pixels sem nuvem ({@code clear}),
 * as médias de todos os pixels com dado ({@code all}) e as contagens. Sem pixel com dado, {@code validPixels}
 * é zero.
 *
 * @param clearPixels pixels classificados como vegetação, solo ou água (SCL 4, 5 e 6)
 * @param validPixels pixels com dado dentro do quadrado (a máscara da cena já tirou o resto)
 */
public record AreaReading(BandMeans clear, BandMeans all, int clearPixels, int validPixels) {
}
