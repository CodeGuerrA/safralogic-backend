package com.safralogic.backend.modules.operation.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListOperationService {

    private final OperationListPort listPort;

    public Page<Operation> execute(Long fieldId, String userId, Pageable pageable) {
        log.info("context=execute, action=listOperations, fieldId={}, userId={}", fieldId, userId);
        if (fieldId == null) {
            return listPort.listByUserId(userId, pageable);
        }
        return listPort.listByFieldId(fieldId, pageable);
    }
}
