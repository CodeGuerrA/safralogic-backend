package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * Relações entre bases e participação de cada cátion na CTC a pH 7,0 - a
 * leitura que o agrônomo faz logo depois do V%.
 */
public record CationBalance(
        CationBalanceIndicator calciumMagnesiumRatio,
        CationBalanceIndicator calciumPotassiumRatio,
        CationBalanceIndicator magnesiumPotassiumRatio,
        CationBalanceIndicator calciumPlusMagnesiumPotassiumRatio,
        CationBalanceIndicator calciumSaturation,
        CationBalanceIndicator magnesiumSaturation,
        CationBalanceIndicator potassiumSaturation,
        /** Participação do K pela Tabela 5A (Cerrado), além do balanço teórico ideal. */
        CationBalanceIndicator potassiumSaturationCerrado,
        /** Fita do balanço: SB, T, relações e participações. */
        List<CalculationStep> steps,
        AgronomicMethod method) {
}
