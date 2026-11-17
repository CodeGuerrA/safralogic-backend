package com.safralogic.backend.modules.alert.infrastructure.source;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.facade.WeatherModuleFacade;
import com.safralogic.backend.modules.weather.domain.model.ForecastAvailability;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.model.RiskLevel;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;

import lombok.RequiredArgsConstructor;

/**
 * Reaproveita a avaliação climática que a tela de agendamento já usa (talhão, fazenda, coordenada, previsão
 * em cache e regra agronômica); não repete regra nenhuma.
 */
@Component
@RequiredArgsConstructor
public class WeatherAlertSourceAdapter implements OperationWeatherPort {

    private final WeatherModuleFacade weatherFacade;

    @Override
    public WeatherCheck check(OperationRef op) {
        OperationType type = OperationType.valueOf(op.typeCode());
        if (!weatherFacade.hasRule(type)) {
            return WeatherCheck.notAssessed();
        }
        OperationWeatherAssessment assessment = weatherFacade.assessOperation(op.fieldId(), type, op.date(), op.userId());
        if (assessment.availability() != ForecastAvailability.AVAILABLE) {
            return WeatherCheck.notAssessed();
        }
        if (!assessment.rulesApplied()) {
            return WeatherCheck.notAssessed();
        }
        if (assessment.risks().isEmpty()) {
            return WeatherCheck.clear();
        }
        boolean anyHigh = assessment.risks().stream().anyMatch(r -> r.level() == RiskLevel.HIGH);
        AlertSeverity severity = anyHigh ? AlertSeverity.HIGH : AlertSeverity.MEDIUM;
        String message = String.join(" ", assessment.risks().stream().map(WeatherRisk::message).toList());
        return WeatherCheck.risk(new WeatherFinding(severity, message));
    }
}
