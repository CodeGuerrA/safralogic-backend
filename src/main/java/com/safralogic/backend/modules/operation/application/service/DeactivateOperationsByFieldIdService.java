package com.safralogic.backend.modules.operation.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar (Soft Delete) todas as operações de um
 * talhão.
 * Utilizado na cascata de exclusões lógicas a partir dos módulos adjacentes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateOperationsByFieldIdService {

    private final OperationFindPort findPort;
    private final OperationSavePort savePort;

    /**
     * Inativa logicamente todas as operações associadas ao fieldId.
     *
     * @param fieldId O ID do talhão que está sendo inativado
     * @param userId  O usuário logado que deflagrou a ação
     */
    public void execute(Long fieldId, String userId) {
        log.info("Iniciando inativacao em cascata de operacoes para o talhao: fieldId={}, userId={}", fieldId, userId);

        List<Operation> operations = findPort.findByFieldId(fieldId);

        if (operations.isEmpty()) {
            log.info("Nenhuma operacao encontrada para inativar. fieldId={}", fieldId);
            return;
        }

        int count = 0;
        for (Operation operation : operations) {
            operation.deactivate();
            savePort.save(operation);
            count++;
        }

        log.info("Inativadas {} operacoes do talhao: fieldId={}", count, fieldId);
    }
}
