package com.safralogic.backend.modules.operation.domain.port;

import java.util.Set;

/**
 * Quais operações de uma safra já têm custo pela baixa de insumo do estoque. É a tomada que o módulo de operação
 * define e o estoque plugia: assim a operação não importa o inventory (que já depende dela, pelos eventos de
 * finalizar e reabrir) e a lista "sem custo" bate com o resumo do resultado da safra.
 */
public interface StockCostCoveragePort {

    /** Ids das operações da safra com saída líquida de estorno acima de zero; vazio quando nenhuma gastou estoque. */
    Set<Long> operationIdsWithStockCost(Long cycleId);
}
