package com.safralogic.backend.modules.operation.application.facade;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;

/**
 * Papel de quem só precisa reconhecer operações pelo id (o extrato do estoque): tipo, data e talhão, de lote.
 * Cada consumidor recebe só este papel, não a fachada larga do módulo.
 */
public interface OperationSummaryLookup {

    /** Só as operações ativas do usuário; as de outro usuário e as excluídas não voltam. */
    List<OperationSummary> summariesByIds(Collection<Long> operationIds, String userId);
}
