package com.safralogic.backend.modules.operation.domain.dto.response;

import java.math.BigDecimal;

/**
 * Custo das operações de uma safra.
 *
 * @param cycleId               a safra
 * @param totalCost             soma dos custos informados em R$; nula quando nenhuma operação tem custo
 * @param operationCount        operações ativas da safra
 * @param operationsWithoutCost quantas delas estão sem custo, para o total não parecer completo
 */
public record CycleCostSummary(Long cycleId, BigDecimal totalCost, long operationCount, long operationsWithoutCost) {
}
