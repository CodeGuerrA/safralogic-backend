package com.safralogic.backend.modules.operation.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinalizeOperationService {

    private final FindOperationService findOperationService;
    private final OperationUpdatePort updatePort;
    private final ApplicationEventPublisher events;

    @Transactional
    public Operation execute(Long id, String userId) {
        log.info("Finalizando operação: id={}, userId={}", id, userId);
        Operation operation = findOperationService.executeForUpdate(id, userId);
        operation.complete();
        Operation saved = updatePort.update(operation);
        // Síncrono e na mesma transação: quem escuta (estoque) pode recusar e a finalização volta atrás.
        events.publishEvent(new OperationCompletedEvent(saved.getId(), saved.getFieldId(), saved.getCycleId(),
                saved.getDate(), userId));
        log.info("Operação finalizada: id={}", saved.getId());
        return saved;
    }
}
