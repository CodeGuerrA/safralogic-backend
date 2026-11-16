package com.safralogic.backend.modules.ndvi.domain.model;

import java.time.LocalDate;

/**
 * Uma passagem do satélite sobre o ponto.
 *
 * @param id                 identificador da cena no catálogo
 * @param date               dia da imagem
 * @param processingBaseline versão do processamento (ex.: "05.12"); a partir da 04.00 a reflectância vem com
 *                           deslocamento de +1000 no número digital
 */
public record SatelliteScene(String id, LocalDate date, String processingBaseline) {
}
