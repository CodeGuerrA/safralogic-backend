package com.safralogic.backend.modules.reports.domain.enums;

import java.util.Map;
import java.util.Set;

/**
 * Situação do relatório pedido. O PDF é montado fora da requisição (RNF07): o pedido nasce em GENERATING e
 * termina em READY ou FAILED, sem volta.
 *
 * <p>Só as transições variam, o comportamento não: por isso a tabela num enum, e não uma classe por estado
 * (vault, principios/design-patterns.md, seção State).
 */
public enum ReportStatus {
    GENERATING,
    READY,
    FAILED;

    private static final Map<ReportStatus, Set<ReportStatus>> ALLOWED = Map.of(
            GENERATING, Set.of(READY, FAILED));

    public boolean canTransitionTo(ReportStatus next) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(next);
    }
}
