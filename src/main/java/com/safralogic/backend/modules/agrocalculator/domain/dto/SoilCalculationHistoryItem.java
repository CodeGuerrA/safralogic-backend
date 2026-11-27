package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Um cálculo do histórico do talhão como o assistente o enxerga, sem a entidade: método, fórmula e fonte do dia
 * do cálculo (o snapshot gravado), de onde vieram os teores, o resultado e quando foi gravado. O resultado já vem
 * com rótulo e unidade em português, os mesmos do PDF e do CSV do cálculo.
 */
public record SoilCalculationHistoryItem(String methodName, String formula, String source, String reportOrigin,
        boolean generatedAutomatically, List<ResultValue> results, LocalDateTime createdAt) {

    /** Um valor do resultado: o rótulo em português, o número já escrito e a unidade (pode ser nula). */
    public record ResultValue(String label, String text, String unit) {
    }
}
