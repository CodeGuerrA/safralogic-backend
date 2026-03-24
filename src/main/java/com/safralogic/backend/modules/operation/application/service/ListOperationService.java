package com.safralogic.backend.modules.operation.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListOperationService {

    private final OperationListPort listPort;
    private final CycleFindPort cycleFindPort;

    public Page<Operation> execute(Long fieldId, String userId, Pageable pageable) {
        log.info("context=execute, action=listOperations, fieldId={}, userId={}", fieldId, userId);
        if (fieldId == null) {
            return listPort.listByUserId(userId, pageable);
        }
        var cycleOptional = cycleFindPort.findActiveByFieldId(fieldId);
        if (cycleOptional.isEmpty()) {
            throw new CycleNotFoundException(
                    CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                    "Nenhum ciclo ativo para fieldId=" + fieldId,
                    null);
        }

        return listPort.listByCycleId(cycleOptional.get().getId(), pageable);
    }
}
