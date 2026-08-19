package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindOperationService {

    private final OperationFindPort findPort;

    public Operation execute(Long id, String userId) {
        log.info("context=execute, action=findOperation, id={}, userId={}", id, userId);
        return findPort.findByIdAndUserId(id, userId).orElseThrow(() -> {
            log.warn("context=execute, action=findOperation, id={}, userId={}, status=not_found", id, userId);
            return new OperationNotFoundException(OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada",
                    id);
        });
    }
}
