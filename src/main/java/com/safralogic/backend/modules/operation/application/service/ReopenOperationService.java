package com.safralogic.backend.modules.operation.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.event.OperationReopenedEvent;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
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
    private final ApplicationEventPublisher events;
    private final OperationAccessGuard guard;

    @Transactional
    public Operation execute(Long id, String userId) {
        log.info("Reabrindo operação: id={}, userId={}", id, userId);
        Operation operation = findOperationService.executeForUpdate(id, userId);
        guard.requireWritableCycle(operation.getCycleId(), userId);
        operation.reopen();
        Operation saved = updatePort.update(operation);
        events.publishEvent(new OperationReopenedEvent(saved.getId(), userId));
        log.info("Operação reaberta: id={}", saved.getId());
        return saved;
    }
}
