package com.safralogic.backend.modules.operation.application.facade;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.operation.application.service.ListOperationSummariesService;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de operação para quem lê de fora do módulo. Só lê: a gravação fica na {@link OperationModuleFacade}.
 * Cada cliente recebe só o papel que usa ({@link OperationSummaryLookup}); a fachada compõe os papéis sobre os
 * services que já existem.
 */
@Component
@RequiredArgsConstructor
public class OperationQueryFacade implements OperationSummaryLookup {

    private final ListOperationSummariesService listSummariesService;

    @Override
    public List<OperationSummary> summariesByIds(Collection<Long> operationIds, String userId) {
        return listSummariesService.execute(operationIds, userId);
    }
}
