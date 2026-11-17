package com.safralogic.backend.modules.alert.infrastructure.source;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsPort;
import com.safralogic.backend.modules.operation.application.facade.PendingOperationSummaryLister;
import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;

import lombok.RequiredArgsConstructor;

/** Traduz o que o módulo de operações entrega para o vocabulário dos alertas (camada anticorrupção). */
@Component
@RequiredArgsConstructor
public class OperationAlertSourceAdapter implements PendingOperationsPort {

    private final PendingOperationSummaryLister pendingOperations;

    @Override
    public List<OperationRef> findPendingBetween(LocalDate from, LocalDate until) {
        return pendingOperations.listPendingBetween(from, until).stream().map(this::toRef).toList();
    }

    @Override
    public List<OperationRef> findPendingBetween(String userId, LocalDate from, LocalDate until) {
        return pendingOperations.listPendingBetween(userId, from, until).stream().map(this::toRef).toList();
    }

    @Override
    public List<OperationRef> findPendingByIds(Collection<Long> operationIds) {
        return pendingOperations.listPendingByIds(operationIds).stream().map(this::toRef).toList();
    }

    private OperationRef toRef(PendingOperationSummary s) {
        return new OperationRef(s.operationId(), s.userId(), s.fieldId(), s.fieldName(), s.farmId(), s.farmName(),
                s.type().name(), s.type().getDescription(), s.date(), s.zarcOutOfWindow());
    }
}
