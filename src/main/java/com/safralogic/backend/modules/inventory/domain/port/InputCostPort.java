package com.safralogic.backend.modules.inventory.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost;

/**
 * Custo dos insumos gastos por safra, para o resultado da safra. Recebe várias safras de uma vez (o comparativo
 * do talhão não faz uma consulta por safra); safra sem gasto de estoque não aparece na lista.
 */
public interface InputCostPort {

    List<CycleInputCost> summarizeByCycle(Collection<Long> cycleIds);

    /**
     * Operações dessas safras que gastaram insumo do estoque (saída líquida de estorno acima de zero): elas já
     * têm custo, mesmo sem o custo informado à mão.
     */
    List<Long> operationIdsWithCost(Collection<Long> cycleIds);
}
