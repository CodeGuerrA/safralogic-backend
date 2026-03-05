package com.safralogic.backend.modules.operation.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

public interface OperationFindPort {
    Optional<Operation> findById(Long id);
}
