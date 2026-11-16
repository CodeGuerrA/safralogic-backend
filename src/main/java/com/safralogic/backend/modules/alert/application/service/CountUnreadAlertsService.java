package com.safralogic.backend.modules.alert.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.port.AlertListPort;

import lombok.RequiredArgsConstructor;

/** O número do sino. Lê só o que está gravado: é consultado de tempos em tempos e não deve ter custo. */
@Service
@RequiredArgsConstructor
public class CountUnreadAlertsService {

    private final AlertListPort listPort;

    public long execute(String userId) {
        return listPort.countUnread(userId);
    }
}
