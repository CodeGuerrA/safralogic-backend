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

    List<CycleCostSummary> summarizeByCycle(Collection<Long> cycleIds);
}
