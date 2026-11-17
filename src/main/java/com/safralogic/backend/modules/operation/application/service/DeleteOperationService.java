package com.safralogic.backend.modules.operation.application.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteOperationService {

    private final FindOperationService findOperationService;
    private final OperationSavePort savePort;
    private final OperationAccessGuard guard;
    private final Clock clock;

    public void execute(Long id, String userId) {
        log.info("context=execute, action=deleteOperation, id={}, userId={}", id, userId);

        Operation operation = findOperationService.execute(id, userId);
        guard.requireWritableCycle(operation.getCycleId(), userId);
        operation.deactivate(LocalDateTime.now(clock));
        savePort.save(operation);

        log.info("Operacao desativada com sucesso: id={}", id);
    }
}
