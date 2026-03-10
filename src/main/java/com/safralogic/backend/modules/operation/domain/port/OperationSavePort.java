package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Port de escrita para operações.
 * Abstrai a persistência do domínio, evitando acoplamento direto com JPA.
 */
public interface OperationSavePort {
    /** Persiste ou atualiza uma única operação. */
    Operation save(Operation operation);

    /**
     * Persiste uma lista de operações em batch.
     * Utilizado na cascata de soft delete para evitar N queries individuais.
     *
     * @param operations lista de operações a serem persistidas
     */
    List<Operation> saveAll(List<Operation> operations);
}
