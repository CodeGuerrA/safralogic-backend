package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

public interface OperationModuleFacade {

    Operation createOperation(CreateOperationDomainRequest request);

    Operation findOperationById(Long id, String userId);

    Page<Operation> listOperationsByField(Long fieldId, String userId, Pageable pageable);
    Page<Operation> listByCycle(Long cycleId, Pageable pageable);

    Operation updateOperation(UpdateOperationDomainRequest request);

    Operation finalizeOperation(Long id, String userId);

    void deleteOperation(Long id, String userId);
}
