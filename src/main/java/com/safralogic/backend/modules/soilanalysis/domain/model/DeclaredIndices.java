package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;

/** Índices como o laboratório imprimiu no laudo; ausentes ficam nulos. */
public record DeclaredIndices(
        BigDecimal sumOfBases,
        BigDecimal totalCec,
        BigDecimal baseSaturation,
        BigDecimal aluminumSaturation) {
}
