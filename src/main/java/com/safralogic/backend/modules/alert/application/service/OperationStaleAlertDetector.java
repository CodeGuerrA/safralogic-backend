package com.safralogic.backend.modules.alert.application.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsByIdReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Os alertas de operação (atraso, clima, plantio fora da janela do ZARC) que perderam a causa: a operação foi
 * finalizada, excluída ou reagendada, ou o clima melhorou. O clima só se reavalia na rotina diária.
 */
@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class OperationStaleAlertDetector implements StaleAlertDetector {

    private final PendingOperationsByIdReader pendingOperations;
    private final OperationWeatherPort weatherPort;

    @Override
    public List<Long> findStaleOnRead(List<Alert> open, LocalDate today) {
        return staleOperationAlertIds(open, today, false);
    }

    @Override
    public DailyPass beginDailyPass(LocalDate today) {
        return page -> staleOperationAlertIds(page, today, true);
    }

    private List<Long> staleOperationAlertIds(List<Alert> open, LocalDate today, boolean checkWeather) {
        List<Alert> operationAlerts = open.stream().filter(a -> a.getOperationId() != null).toList();
        if (operationAlerts.isEmpty()) {
            return List.of();
        }
        Map<Long, OperationRef> pending = pendingOperations
                .findPendingByIds(operationAlerts.stream().map(Alert::getOperationId).distinct().toList())
                .stream().collect(Collectors.toMap(OperationRef::operationId, Function.identity()));

        List<Long> stale = new ArrayList<>();
        for (Alert alert : operationAlerts) {
            OperationRef op = pending.get(alert.getOperationId());
            if (isStale(alert, op, today, checkWeather)) {
                stale.add(alert.getId());
            }
        }
        return stale;
    }

    private boolean isStale(Alert alert, OperationRef op, LocalDate today, boolean checkWeather) {
        if (op == null) {
            return true; // finalizada ou excluída
        }
        if (alert.getType() == AlertType.OVERDUE_OPERATION) {
            // reagendada (para hoje, depois, ou outro dia atrasado): o aviso era de outra data
            return !op.date().isBefore(today) || !op.date().equals(alert.getReferenceDate());
        }
        if (alert.getType() == AlertType.ZARC_PLANTING_OUT_OF_WINDOW) {
            // a data mudou, ou voltou para dentro da janela (retrato novo): o aviso era de outro fato
            return !op.zarcOutOfWindow() || !op.date().equals(alert.getReferenceDate());
        }
        boolean dateChangedOrPast = !op.date().equals(alert.getReferenceDate()) || op.date().isBefore(today);
        if (dateChangedOrPast) {
            return true;
        }
        return checkWeather && safeCheck(op).status() == WeatherCheck.Status.CLEAR;
    }

    private WeatherCheck safeCheck(OperationRef op) {
        try {
            return weatherPort.check(op);
        } catch (RuntimeException e) {
            log.warn("context=OperationStaleAlertDetector, action=weatherCheck, result=failed, operationId={}", op.operationId(), e);
            return WeatherCheck.notAssessed();
        }
    }
}
