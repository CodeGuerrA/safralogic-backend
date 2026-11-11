package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
    public Operation execute(Long id, String userId) {
        log.info("Finalizando operação: id={}, userId={}", id, userId);
        Operation operation = findOperationService.executeForUpdate(id, userId);
        operation.complete();
        Operation saved = updatePort.update(operation);
        log.info("Operação finalizada: id={}", saved.getId());
        return saved;
    }
}
