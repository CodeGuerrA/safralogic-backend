package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * Recomendação de calagem. Os índices que entraram na conta voltam junto para
 * o agrônomo conferir a dose sem refazer o cálculo.
 * totalTons é nulo quando a área não foi informada.
 */
public record LimingRequirement(
        BigDecimal currentBaseSaturation,
        BigDecimal targetBaseSaturation,
        BigDecimal totalCec,
        BigDecimal correctionFactor,
        BigDecimal dosePerHectareTons,
        BigDecimal totalTons,
        AgronomicMethod method) {
}
