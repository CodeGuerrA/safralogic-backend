package com.safralogic.backend.modules.operation.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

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
            return SpringPages.toPage(
                listPort.listByUserId(userId, SpringPages.toQuery(pageable)), pageable);
        }
        var cycleOptional = cycleFindPort.findActiveByFieldId(fieldId);
        if (cycleOptional.isEmpty()) {
            // Talhão sem safra ativa não tem operações a mostrar: lista vazia, não erro.
            return Page.empty(pageable);
        }

        return SpringPages.toPage(
                listPort.listByCycleId(cycleOptional.get().getId(), SpringPages.toQuery(pageable)), pageable);
    }
}
