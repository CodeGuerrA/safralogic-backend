package com.safralogic.backend.modules.alert.application.service;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsInWindowReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Os alertas que nascem de uma operação pendente: plantio fora da janela do ZARC, operação atrasada e, só na
 * rotina e só para o que ainda não venceu, risco de clima. A previsão que não veio não gera nem derruba nada.
 */
@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class OperationAlertCandidateSource implements AlertCandidateSource {

    private final PendingOperationsInWindowReader pendingOperations;
    private final OperationWeatherPort weatherPort;
    private final AlertSettings settings;

    @Override
    public String phase() {
        return "operations";
    }

    @Override
    public void forEachCandidate(LocalDate today, Consumer<Alert> sink) {
        emit(pendingOperations.findPendingBetween(
                today.minusDays(settings.overdueLookbackDays()), today.plusDays(settings.weatherHorizonDays())),
                today, true, sink);
    }

    /** Sem clima (previsão externa): esse fica com a rotina de hora em hora. */
    @Override
    public void forEachCandidateOf(String userId, LocalDate today, Consumer<Alert> sink) {
        emit(pendingOperations.findPendingBetween(
                userId, today.minusDays(settings.overdueLookbackDays()), today.minusDays(1)), today, false, sink);
    }

    private void emit(List<OperationRef> operations, LocalDate today, boolean withWeather, Consumer<Alert> sink) {
        for (OperationRef op : operations) {
            if (op.zarcOutOfWindow()) {
                sink.accept(Alert.zarcPlantingOutOfWindow(op));
            }
            if (op.date().isBefore(today)) {
                sink.accept(Alert.overdueOperation(op, today));
            } else if (withWeather) {
                Alert weather = weatherAlertOrNull(op);
                if (weather != null) {
                    sink.accept(weather);
                }
            }
        }
    }

    private Alert weatherAlertOrNull(OperationRef op) {
        try {
            WeatherCheck check = weatherPort.check(op);
            return check.status() == WeatherCheck.Status.RISK ? Alert.weatherRisk(op, check.finding()) : null;
        } catch (RuntimeException e) {
            log.warn("context=OperationAlertCandidateSource, action=weatherCheck, result=failed, operationId={}", op.operationId(), e);
            return null;
        }
    }
}
