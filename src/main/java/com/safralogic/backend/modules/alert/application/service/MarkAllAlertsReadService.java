package com.safralogic.backend.modules.alert.application.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.port.AlertUpdatePort;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MarkAllAlertsReadService {

    private final AlertUpdatePort updatePort;
    private final Clock clock;

    /** @return quantos alertas passaram a lidos */
    public int execute(String userId) {
        return updatePort.markAllRead(userId, LocalDateTime.now(clock));
    }
}
