package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;

/** Teores de uma camada já convertidos para cmolc/dm3; ausentes ficam nulos. */
public record LayerContents(
        BigDecimal calcium,
        BigDecimal magnesium,
        BigDecimal potassium,
        BigDecimal sodium,
        BigDecimal aluminum,
        BigDecimal potentialAcidity) {
}
