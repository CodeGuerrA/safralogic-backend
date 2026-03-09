package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.port.OperationDeletePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteOperationService {

    private final FindOperationService findOperationService;
    private final OperationDeletePort deletePort;

    public void execute(Long id, String userId) {
        log.info("context=execute, action=deleteOperation, id={}, userId={}", id, userId);
        // Garante que existe antes de deletar
        findOperationService.execute(id, userId);
        deletePort.deleteById(id);
    }
}
