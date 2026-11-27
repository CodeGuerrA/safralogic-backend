package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.time.LocalDateTime;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

/**
 * Um cálculo do histórico do talhão como o assistente o enxerga, sem a entidade: método, fórmula e fonte do dia
 * do cálculo (o snapshot gravado), de onde vieram os teores, o resultado e quando foi gravado.
 */
public record SoilCalculationHistoryItem(String methodName, String formula, String source, String reportOrigin,
        boolean generatedAutomatically, Map<String, Object> result, LocalDateTime createdAt) {

    public static SoilCalculationHistoryItem of(SoilCalculation calculation) {
        return new SoilCalculationHistoryItem(calculation.getMethodName(), calculation.getFormula(),
                calculation.getSource(),
                calculation.getReportOrigin() == null ? null : calculation.getReportOrigin().description(),
                calculation.isGeneratedAutomatically(), calculation.getResult(), calculation.getCreatedAt());
    }
}
