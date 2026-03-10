package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

public interface OperationFindPort {
    Optional<Operation> findById(Long id);

    List<Operation> findByFieldId(Long fieldId);
}
