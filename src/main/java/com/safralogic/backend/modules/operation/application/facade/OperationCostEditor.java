package com.safralogic.backend.modules.operation.application.facade;

import java.math.BigDecimal;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lança o custo de uma operação (hoje, o assistente). Confere o dono em cada chamada. */
public interface OperationCostEditor extends OwnedOperationFinder {

    /**
     * Corrige só o custo (null = sem custo), em operação pendente ou finalizada e sem reabri-la. Recusa com 422 se a
     * safra já foi encerrada.
     */
    Operation updateCost(Long id, BigDecimal cost, String userId);
}
