package com.safralogic.backend.modules.operation.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationByOwnerReader;
import com.safralogic.backend.modules.operation.domain.port.OperationRestorePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Desfaz a exclusão de uma operação (§2.4: "A exclui, B conclui" vira conflito com "Restaurar").
 * Idempotente: operação já ativa e do usuário volta como está. A posse vai na consulta: operação de
 * outra conta, ou de talhão excluído, é "não encontrada".
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RestoreOperationService {

    private final OperationByOwnerReader ownerReader;
    private final OperationRestorePort restorePort;
    private final OperationAccessGuard guard;

    // Numa transação só: se a safra da operação restaurada estiver encerrada, a recusa desfaz a restauração.
    @Transactional
    public Operation execute(Long id, String userId) {
        log.info("context=execute, action=restoreOperation, id={}, userId={}", id, userId);
        Optional<Operation> active = ownerReader.findByIdAndUserId(id, userId);
        if (active.isPresent()) {
            return active.get(); // já ativa: nada a gravar, então nada a conferir
        }
        Operation restored = restorePort.restore(id, userId)
                .orElseThrow(() -> new OperationNotFoundException(OperationErrorCode.OPERATION_NOT_FOUND,
                        "Operação não encontrada", id));
        guard.requireWritableCycle(restored.getCycleId(), userId);
        return restored;
    }
}
