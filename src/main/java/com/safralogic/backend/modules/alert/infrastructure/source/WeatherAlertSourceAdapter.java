package com.safralogic.backend.modules.alert.infrastructure.source;

import java.util.EnumSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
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

    /**
     * Tipos que têm regra de clima no OperationWeatherRiskAnalyzer. Local de propósito: o analisador ainda
     * não expõe "este tipo tem regra?"; quando expuser (hasRule), troque esta lista pela chamada.
     */
    private static final Set<OperationType> TYPES_WITH_RULE =
            EnumSet.of(OperationType.SPRAYING, OperationType.HARVESTING, OperationType.PLANTING);

    private final AssessOperationWeatherService assessService;

    @Override
    public WeatherCheck check(OperationRef op) {
        if (!TYPES_WITH_RULE.contains(op.type())) {
            return WeatherCheck.notAssessed();
        }
        OperationWeatherAssessment assessment = assessService.execute(op.fieldId(), op.type(), op.date(), op.userId());
        if (assessment.availability() != ForecastAvailability.AVAILABLE) {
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
