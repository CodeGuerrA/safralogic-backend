package com.safralogic.backend.modules.alert.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.port.AlertListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListAlertsService {

    private final AlertListPort listPort;
    private final ReconcileAlertsService reconcileService;

    public Page<Alert> execute(String userId, boolean includeResolved, Pageable pageable) {
        try {
            reconcileService.reconcileOnRead(userId);
        } catch (RuntimeException e) {
            // Conferir o que mudou é melhoria; não pode impedir a pessoa de ver os avisos.
            log.warn("context=ListAlertsService, action=reconcileOnRead, result=failed", e);
        }
        return SpringPages.toPage(listPort.listByUser(userId, includeResolved, SpringPages.toQuery(pageable)), pageable);
    }
}
