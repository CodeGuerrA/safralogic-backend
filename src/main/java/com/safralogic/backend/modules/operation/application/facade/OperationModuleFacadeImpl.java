package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.operation.application.service.*;
import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class OperationModuleFacadeImpl implements OperationModuleFacade {

    private final CreateOperationService createService;
    private final FindOperationService findService;
    private final ListOperationService listService;
    private final UpdateOperationService updateService;
    private final DeleteOperationService deleteService;

    @Override
    public Operation createOperation(CreateOperationDomainRequest request) {
        return createService.execute(request);
    }

    @Override
    public Operation findOperationById(Long id) {
        return findService.execute(id);
    }

    @Override
    public Page<Operation> listOperationsByField(Long fieldId, Pageable pageable) {
        return listService.execute(fieldId, pageable);
    }

    @Override
    public Operation updateOperation(UpdateOperationDomainRequest request) {
        return updateService.execute(request);
    }

    @Override
    public void deleteOperation(Long id) {
        deleteService.execute(id);
    }
}
