package com.safralogic.backend.modules.operation.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListOperationsByCycleService {

    private final OperationListPort listPort;

    public Page<Operation> execute(Long cycleId, Pageable pageable) {
        log.debug("Listando operações por ciclo: cycleId={}", cycleId);
        return SpringPages.toPage(
                listPort.listByCycleId(cycleId, SpringPages.toQuery(pageable)), pageable);
    }

    /** As do ciclo que ainda não têm custo lançado, da mais recente à mais antiga. */
    public Page<Operation> executeWithoutCost(Long cycleId, Pageable pageable) {
        log.debug("Listando operações sem custo do ciclo: cycleId={}", cycleId);
        return SpringPages.toPage(
                listPort.listWithoutCostByCycleId(cycleId, SpringPages.toQuery(pageable)), pageable);
    }
}
