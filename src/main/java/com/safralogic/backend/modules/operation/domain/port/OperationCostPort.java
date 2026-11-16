package com.safralogic.backend.modules.operation.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;

/**
 * Soma dos custos das operações por safra, usada pelo resultado da safra.
 *
 * <p>
 * Recebe várias safras de uma vez para o comparativo do talhão não fazer uma consulta por safra.
 * Só conta operação ativa; safra sem operação não aparece na lista.
 */
public interface OperationCostPort {

    /**
     * @param coveredOperationIds operações que têm custo por outra via (os insumos baixados do estoque); elas não
     *                            contam como "sem custo" mesmo sem o custo informado
     */
    List<CycleCostSummary> summarizeByCycle(Collection<Long> cycleIds, Collection<Long> coveredOperationIds);
}
