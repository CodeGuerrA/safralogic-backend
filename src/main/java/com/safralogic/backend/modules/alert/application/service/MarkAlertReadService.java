package com.safralogic.backend.modules.alert.application.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.application.exception.AlertNotFoundException;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.port.AlertFindPort;
import com.safralogic.backend.modules.alert.domain.port.AlertReadMarker;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MarkAlertReadService {

    private final AlertFindPort findPort;
    private final AlertReadMarker readMarker;
    private final Clock clock;

    public Alert execute(Long alertId, String userId) {
        // O dono entra na busca: alerta de outro usuário responde igual a um que não existe.
        Alert alert = findPort.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new AlertNotFoundException(alertId));
        if (!alert.isUnread()) {
            return alert;
        }
        readMarker.markRead(alertId, userId, LocalDateTime.now(clock));
        // Relê: se outra chamada marcou no mesmo instante, a hora que vale é a da primeira.
        return findPort.findByIdAndUserId(alertId, userId).orElseThrow(() -> new AlertNotFoundException(alertId));
    }
}
