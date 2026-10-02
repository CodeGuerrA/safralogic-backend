package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;

/**
 * Recomendação de gessagem. A dose é sempre calculada; a indicação depende dos
 * dados da camada subsuperficial e pode ficar indefinida.
 */
public record GypsumRequirement(
        BigDecimal dosePerHectareKg,
        BigDecimal totalKg,
        GypsumRecommendation recommendation,
        String recommendationReason,
        /** Custo pela dose e o preço informado; nulo sem preço. */
        CorrectionCost cost,
        /** Fita do gesso: argila em %, indicação, dose e total. */
        List<CalculationStep> steps,
        AgronomicMethod method) {
}
