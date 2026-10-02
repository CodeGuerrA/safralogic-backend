package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * Recomendação de calagem. Os índices que entraram na conta voltam junto para
 * o agrônomo conferir a dose sem refazer o cálculo.
 *
 * referenceDosePerHectareTons é a NC do manual (0-20 cm, área total, já
 * corrigida pelo PRNT); dosePerHectareTons é a quantidade a aplicar depois do
 * ajuste de profundidade e superfície — iguais quando a aplicação é a padrão.
 * totalTons é nulo quando a área não foi informada.
 */
public record LimingRequirement(
        BigDecimal currentBaseSaturation,
        BigDecimal targetBaseSaturation,
        BigDecimal totalCec,
        BigDecimal correctionFactor,
        BigDecimal referenceDosePerHectareTons,
        LimeApplication application,
        BigDecimal dosePerHectareTons,
        BigDecimal totalTons,
        /** Custo pela dose aplicada e o preço informado; nulo sem preço. */
        CorrectionCost cost,
        /** Fita de cálculo: cada passo com fórmula, números substituídos e fonte. */
        List<CalculationStep> steps,
        AgronomicMethod method) {
}
