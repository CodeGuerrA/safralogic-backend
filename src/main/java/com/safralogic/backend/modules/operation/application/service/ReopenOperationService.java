package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Reabre uma operação finalizada: ela volta para pendente para ser corrigida e
 * finalizada de novo. A busca já vem restrita ao dono, e a regra de que só a
 * finalizada se reabre fica na entidade ({@link Operation#reopen()}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReopenOperationService {

    private final FindOperationService findOperationService;
    private final OperationUpdatePort updatePort;

    @Transactional
    public Operation execute(Long id, String userId) {
        log.info("Reabrindo operação: id={}, userId={}", id, userId);
        Operation operation = findOperationService.executeForUpdate(id, userId);
        try {
            operation.reopen();
        } catch (OperationStateException refusal) {
            throw new OperationBusinessException(refusal);
        }
        Operation saved = updatePort.update(operation);
        log.info("Operação reaberta: id={}", saved.getId());
        return saved;
    }
}
