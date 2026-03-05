package com.safralogic.backend.modules.operation.domain.port;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

public interface OperationSavePort {
    Operation save(Operation operation);
}
