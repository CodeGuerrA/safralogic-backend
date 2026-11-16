package com.safralogic.backend.modules.operation.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.operation.application.service.*;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class OperationModuleFacadeImpl implements OperationModuleFacade {

    private final OperationAccessGuard guard;
    private final CreateOperationService createService;
    private final ListOperationsByCycleService listOperationsByCycleService;
    private final FindOperationService findService;
    private final ListOperationService listService;
    private final UpdateOperationService updateService;
    private final UpdateOperationCostService updateCostService;
    private final FinalizeOperationService finalizeService;
    private final ReopenOperationService reopenService;
    private final DeleteOperationService deleteService;
    private final RescheduleOperationService rescheduleService;
    private final RestoreOperationService restoreService;
    private final FindOperationsByFieldNameService findByFieldNameService;
    private final FindPendingOperationsByFieldNameService findPendingByFieldNameService;
    private final ListScheduledOperationsService listScheduledService;
    private final ListPendingOperationSummariesService listPendingSummariesService;

    @Override
    public CreateOperationResult createOperation(CreateOperationDomainRequest request) {
        guard.requireOwnedTarget(request.fieldId(), request.cycleId(), request.userId());
        return createService.execute(request);
    }

    @Override
    public Operation findOperationById(Long id, String userId) {
        return findService.execute(id, userId);
    }

    @Override
    public Operation findOperationByIdForUpdate(Long id, String userId) {
        return findService.executeForUpdate(id, userId);
    }

    @Override
    public Page<Operation> listOperationsByField(Long fieldId, String userId, Pageable pageable) {
        if (fieldId != null) {
            guard.requireOwnedField(fieldId, userId);
        }
        return listService.execute(fieldId, userId, pageable);
    }

    @Override
    public Operation rescheduleOperation(Long id, String userId, LocalDate newDate, LocalTime newTime) {
        return rescheduleService.execute(userId, id, newDate, newTime);
    }

    @Override
    public Operation updateOperation(UpdateOperationDomainRequest request) {
        guard.requireOwnedTarget(request.fieldId(), request.cycleId(), request.userId());
        return updateService.execute(request);
    }

    @Override
    public Operation updateCost(Long id, BigDecimal cost, String userId) {
        return updateCostService.execute(id, cost, userId);
    }

    @Override
    public Operation finalizeOperation(Long id, String userId, String completionNotes) {
        return finalizeService.execute(id, userId, completionNotes);
    }

    @Override
    public Operation reopenOperation(Long id, String userId) {
        return reopenService.execute(id, userId);
    }

    @Override
    public Operation restoreOperation(Long id, String userId) {
        return restoreService.execute(id, userId);
    }

    @Override
    public void deleteOperation(Long id, String userId) {
        deleteService.execute(id, userId);
    }

    @Override
    public Page<Operation> listByCycle(Long cycleId, Pageable pageable, String userId) {
        guard.requireOwnedCycle(cycleId, userId);
        return listOperationsByCycleService.execute(cycleId, pageable);
    }

    @Override
    public Page<Operation> listWithoutCostByCycle(Long cycleId, Pageable pageable, String userId) {
        guard.requireOwnedCycle(cycleId, userId);
        return listOperationsByCycleService.executeWithoutCost(cycleId, pageable);
    }

    @Override
    public List<OperationResponseDetails> listByFieldName(String fieldName, String userId) {
        return findByFieldNameService.execute(fieldName, userId);
    }

    @Override
    public List<OperationAIPendingResponse> listPendingByFieldName(String fieldName, String userId) {
        return findPendingByFieldNameService.execute(fieldName, userId);
    }

    @Override
    public List<OperationResponseDetails> listScheduled(String userId) {
        return listScheduledService.execute(userId);
    }

    @Override
    public List<PendingOperationSummary> listPendingBetween(LocalDate from, LocalDate until) {
        return listPendingSummariesService.between(from, until);
    }

    @Override
    public List<PendingOperationSummary> listPendingBetween(String userId, LocalDate from, LocalDate until) {
        return listPendingSummariesService.between(userId, from, until);
    }

    @Override
    public List<PendingOperationSummary> listPendingByIds(Collection<Long> operationIds) {
        return listPendingSummariesService.byIds(operationIds);
    }
}
