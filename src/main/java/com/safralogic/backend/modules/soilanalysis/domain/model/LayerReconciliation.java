package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

/**
 * Resultado da reconferência de uma camada. O status geral e a maior
 * divergência são derivados das conferências por índice — nunca calculados
 * por fora, para que resumo e detalhe não possam discordar.
 */
public record LayerReconciliation(
        ConsistencyStatus status,
        BigDecimal maxDivergencePct,
        List<IndexCheck> checks) {

    public static LayerReconciliation of(List<IndexCheck> checks) {
        return new LayerReconciliation(overallStatus(checks), maxDivergence(checks), List.copyOf(checks));
    }

    private static ConsistencyStatus overallStatus(List<IndexCheck> checks) {
        if (checks.stream().anyMatch(c -> c.status() == ConsistencyStatus.DIVERGENT)) {
            return ConsistencyStatus.DIVERGENT;
        }
        return checks.stream().anyMatch(c -> c.status() == ConsistencyStatus.OK)
                ? ConsistencyStatus.OK
                : ConsistencyStatus.NOT_POSSIBLE;
    }

    private static BigDecimal maxDivergence(List<IndexCheck> checks) {
        return checks.stream()
                .map(IndexCheck::divergencePct)
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(null);
    }
}
