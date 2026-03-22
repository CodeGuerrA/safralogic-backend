package com.safralogic.backend.modules.operation.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

public interface OperationListPort {
    Page<Operation> listByFieldId(Long fieldId, Pageable pageable);
    Page<Operation> listByUserId(String userId, Pageable pageable);
    Page<Operation> listByCycleId(Long cycleId, Pageable pageable);
}
