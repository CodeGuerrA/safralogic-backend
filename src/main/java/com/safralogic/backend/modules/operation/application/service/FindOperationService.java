package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindOperationService {

    private final OperationFindPort findPort;

    public Operation execute(Long id) {
        log.info("context=execute, action=findOperation, id={}", id);
        return findPort.findById(id).orElseThrow(() -> {
            log.warn("context=execute, action=findOperation, id={}, status=not_found", id);
            return new OperationNotFoundException(OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada", id);
        });
    }
}
