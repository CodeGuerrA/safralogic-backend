package com.safralogic.backend.modules.operation.application.service;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;
import com.safralogic.backend.modules.operation.domain.port.OperationSummaryListPort;

import lombok.RequiredArgsConstructor;

/** Resumo das operações do usuário pelos ids, numa consulta só; sem ids, nada é consultado. */
@Service
@RequiredArgsConstructor
public class ListOperationSummariesService {

    private final OperationSummaryListPort listPort;

    public List<OperationSummary> execute(Collection<Long> operationIds, String userId) {
        List<Long> distinct = operationIds.stream().distinct().toList();
        return distinct.isEmpty() ? List.of() : listPort.listSummariesByIdsAndUserId(distinct, userId);
    }
}
