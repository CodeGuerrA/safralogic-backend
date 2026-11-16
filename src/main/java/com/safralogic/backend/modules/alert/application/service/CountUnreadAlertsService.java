package com.safralogic.backend.modules.alert.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.port.AlertListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * O número do sino. Antes de contar, gera o que já venceu para este usuário (atraso e laudo, sem clima) e tira o
 * que deixou de valer, para o aviso aparecer na hora e não só na próxima rotina. Falha na conferência não
 * derruba a contagem: ela mostra o que já está gravado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CountUnreadAlertsService {

    private final AlertListPort listPort;
    private final GenerateAlertsService generateService;
    private final ReconcileAlertsService reconcileService;

    public long execute(String userId) {
        try {
            generateService.generateForUser(userId);
        } catch (RuntimeException e) {
            log.warn("context=CountUnreadAlertsService, action=generateForUser, result=failed", e);
        }
        try {
            reconcileService.reconcileOnRead(userId);
        } catch (RuntimeException e) {
            log.warn("context=CountUnreadAlertsService, action=reconcileOnRead, result=failed", e);
        }
        return listPort.countUnread(userId);
    }
}
