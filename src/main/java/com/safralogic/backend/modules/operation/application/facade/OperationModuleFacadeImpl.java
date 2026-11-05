package com.safralogic.backend.modules.operation.application.facade;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.operation.application.service.*;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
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
    private final FinalizeOperationService finalizeService;
    private final ReopenOperationService reopenService;
    private final DeleteOperationService deleteService;
    private final RescheduleOperationService rescheduleService;
    private final RestoreOperationService restoreService;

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
    public Operation finalizeOperation(Long id, String userId) {
        return finalizeService.execute(id, userId);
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
}
