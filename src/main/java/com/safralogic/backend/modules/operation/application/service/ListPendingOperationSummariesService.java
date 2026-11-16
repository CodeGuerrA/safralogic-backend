package com.safralogic.backend.modules.operation.application.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;
import com.safralogic.backend.modules.operation.domain.port.PendingOperationSummaryListPort;

import lombok.RequiredArgsConstructor;

/**
 * Operações pendentes de todos os usuários, para o job de alertas. Não recebe usuário porque quem chama é
 * rotina do sistema, nunca requisição de pessoa; o dono vem junto no resultado.
 */
@Service
@RequiredArgsConstructor
public class ListPendingOperationSummariesService {

    private final PendingOperationSummaryListPort listPort;

    public List<PendingOperationSummary> between(LocalDate from, LocalDate until) {
        return listPort.listPendingSummariesBetween(from, until);
    }

    /** Só as de um usuário, para a conferência na leitura; o id vem do usuário autenticado, nunca de parâmetro. */
    public List<PendingOperationSummary> between(String userId, LocalDate from, LocalDate until) {
        return listPort.listPendingSummariesBetween(userId, from, until);
    }

    public List<PendingOperationSummary> byIds(Collection<Long> operationIds) {
        return listPort.listPendingSummariesByIds(operationIds);
    }
}
