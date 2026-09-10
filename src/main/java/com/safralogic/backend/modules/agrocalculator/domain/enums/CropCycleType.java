package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Multiplicador da dose de gesso por ciclo da cultura: anuais corrigem a
 * camada de 20-60 cm e perenes a de 20-80 cm, daí o fator maior.
 * Fonte: Circular Técnica 32, Embrapa Cerrados, 2005.
 */
@Getter
@RequiredArgsConstructor
public enum CropCycleType {

    ANNUAL(new BigDecimal("50")),
    PERENNIAL(new BigDecimal("75"));

    private final BigDecimal gypsumClayFactor;
}
