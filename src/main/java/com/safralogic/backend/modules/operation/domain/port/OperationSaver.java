package com.safralogic.backend.modules.operation.domain.port;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem grava uma operação de cada vez (criar, excluir logicamente). */
public interface OperationSaver {

    /** Persiste ou atualiza uma única operação. */
    Operation save(Operation operation);
}
