package com.safralogic.backend.modules.operation.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Port de Saída: restaurar uma operação excluída (soft delete). A posse é checada na própria
 * consulta (dono do talhão); talhão excluído não deixa a operação voltar.
 */
public interface OperationRestorePort {

    /** @return a operação restaurada, ou vazio se não existe excluída para este dono. */
    Optional<Operation> restore(Long id, String userId);
}
