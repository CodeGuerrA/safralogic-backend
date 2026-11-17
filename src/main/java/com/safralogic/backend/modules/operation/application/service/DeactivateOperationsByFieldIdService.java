package com.safralogic.backend.modules.operation.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationBatchSaver;
import com.safralogic.backend.modules.operation.domain.port.OperationsByFieldReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar (Soft Delete) todas as operações de um
 * talhão.
 * Utilizado na cascata de exclusões lógicas a partir dos módulos adjacentes
 * (Field → Operation).
 *
 * <p>
 * Utiliza {@code saveAll} em batch ao invés de N saves individuais para evitar
 * N+1 queries ao banco durante a cascata de soft delete.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateOperationsByFieldIdService {

    private final OperationsByFieldReader findPort;
    private final OperationBatchSaver savePort;
    private final Clock clock;

    /**
     * Inativa logicamente todas as operações associadas ao fieldId.
     * Aplica soft delete em batch para garantir performance em talhões com muitas
     * operações.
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

        // Aplica o soft delete em memória em todas as operações antes de persistir em
        // batch
        LocalDateTime now = LocalDateTime.now(clock);
        operations.forEach(operation -> operation.deactivate(now));
        savePort.saveAll(operations);

        log.info("Inativadas {} operacoes do talhao em batch: fieldId={}", operations.size(), fieldId);
    }
}
