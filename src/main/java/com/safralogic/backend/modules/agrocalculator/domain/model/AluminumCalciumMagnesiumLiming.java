package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.BufferCapacitySource;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;

public record AluminumCalciumMagnesiumLiming(
        /** Y, capacidade-tampão da acidez. */
        BigDecimal bufferCapacity,
        BufferCapacitySource bufferCapacitySource,
        /** t, CTC efetiva (SB + Al), cmolc/dm3. */
        BigDecimal effectiveCec,
        BigDecimal maxAluminumSaturation,
        BigDecimal requiredCalciumMagnesium,
        /** CA = Y × [Al − (mt × t / 100)], no mínimo zero, t/ha. */
        BigDecimal acidityCorrectionTons,
        /** CD = X − (Ca + Mg), no mínimo zero, t/ha. */
        BigDecimal deficiencyCorrectionTons,
        /** NC = CA + CD, carbonato de cálcio PRNT 100%, 0-20 cm, área total. */
        BigDecimal requirementTons,
        BigDecimal limestonePrnt,
        BigDecimal correctionFactor,
        /** NC corrigida pelo PRNT: 0-20 cm, área total. */
        BigDecimal referenceDosePerHectareTons,
        LimeApplication application,
        /** Quantidade a aplicar, depois do ajuste de profundidade e superfície. */
        BigDecimal dosePerHectareTons,
        BigDecimal totalTons,
        /** Cultura do Quadro 8.1, quando escolhida. */
        LimingCrop crop,
        /** Observação do manual e limite de dose por aplicação excedido; vazio quando não há. */
        List<String> cropWarnings,
        /** Custo pela dose aplicada e o preço informado; nulo sem preço. */
        CorrectionCost cost,
        List<CalculationStep> steps,
        AgronomicMethod method) {
}
