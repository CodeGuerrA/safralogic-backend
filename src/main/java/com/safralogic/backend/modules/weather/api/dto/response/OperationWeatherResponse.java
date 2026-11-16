package com.safralogic.backend.modules.weather.api.dto.response;

import java.util.List;

import com.safralogic.backend.modules.weather.domain.model.ForecastAvailability;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Contrato HTTP da avaliação climática.
 *
 * {@code safe} só é verdadeiro quando houve previsão de fato e uma regra foi aplicada — a tela não deve
 * inferir segurança a partir de uma lista de riscos vazia. {@code rulesApplied} é aditivo: cliente antigo
 * que o ignora continua lendo os mesmos campos.
 */
public record OperationWeatherResponse(
        @Schema(description = "AVAILABLE, NO_FORECAST ou UNAVAILABLE") ForecastAvailability availability,
        @Schema(description = "Verdadeiro apenas com previsão disponível, regra aplicada e nenhum risco") boolean safe,
        @Schema(description = "Falso quando o tipo de operação não tem regra climática (adubação, calagem, outro) ou não houve avaliação; "
                + "nesse caso risks vazio não significa condições favoráveis") boolean rulesApplied,
        @Schema(description = "Motivo, quando não há previsão") String reason,
        List<RiskItem> risks,
        ForecastSummary forecast) {

    public record RiskItem(
            @Schema(description = "HIGH ou MEDIUM", example = "HIGH") String level,
            @Schema(example = "Vento de 18 km/h inadequado (deriva).") String message) {
    }

    public record ForecastSummary(
            @Schema(example = "18.2") Double windSpeedKmh,
            @Schema(example = "0.0") Double precipitationMm,
            @Schema(example = "10") Integer precipitationProbabilityPercent,
            @Schema(example = "43.0") Double humidityPercent,
            @Schema(example = "31.4") Double maxTemperatureCelsius,
            @Schema(example = "17.9") Double minTemperatureCelsius) {
    }

    public static OperationWeatherResponse from(OperationWeatherAssessment assessment) {
        return new OperationWeatherResponse(
                assessment.availability(),
                assessment.isSafe(),
                assessment.rulesApplied(),
                assessment.reason(),
                assessment.risks().stream().map(OperationWeatherResponse::toItem).toList(),
                toSummary(assessment));
    }

    private static RiskItem toItem(WeatherRisk risk) {
        return new RiskItem(risk.level().name(), risk.message());
    }

    private static ForecastSummary toSummary(OperationWeatherAssessment assessment) {
        if (assessment.forecast() == null) {
            return null;
        }
        return new ForecastSummary(
                assessment.forecast().maxWindSpeedKmh(),
                assessment.forecast().precipitationMm(),
                assessment.forecast().precipitationProbabilityPercent(),
                assessment.forecast().meanHumidityPercent(),
                assessment.forecast().maxTemperatureCelsius(),
                assessment.forecast().minTemperatureCelsius());
    }
}
