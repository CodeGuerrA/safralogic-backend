package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem grava várias operações de uma vez (a cascata de soft delete do talhão). */
public interface OperationBatchSaver {

    /**
     * Persiste uma lista de operações em batch.
     * Utilizado na cascata de soft delete para evitar N queries individuais.
     *
     * @param operations lista de operações a serem persistidas
     */
    List<Operation> saveAll(List<Operation> operations);
}
