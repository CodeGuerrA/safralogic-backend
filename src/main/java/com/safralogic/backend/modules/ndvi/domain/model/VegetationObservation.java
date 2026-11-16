package com.safralogic.backend.modules.ndvi.domain.model;

import java.time.LocalDate;

import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;

/**
 * Índices de uma imagem. NDVI e EVI em reflectância de superfície, de -1 a 1.
 */
public record VegetationObservation(LocalDate date, double ndvi, double evi, ObservationQuality quality,
        String sceneId) {
}
