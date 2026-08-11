package com.safralogic.backend.modules.weather.domain.model;

import java.util.List;

/**
 * Resultado da avaliação climática de uma operação agendada.
 *
 * O campo {@code availability} é o que impede a leitura errada: só faz sentido
 * interpretar {@code risks} vazio como "pode operar" quando a previsão está
 * AVAILABLE.
 */
public record OperationWeatherAssessment(
        ForecastAvailability availability,
        List<WeatherRisk> risks,
        DailyForecast forecast,
        String reason) {

    public static OperationWeatherAssessment assessed(List<WeatherRisk> risks, DailyForecast forecast) {
        return new OperationWeatherAssessment(ForecastAvailability.AVAILABLE, risks, forecast, null);
    }

    public static OperationWeatherAssessment noForecast(String reason) {
        return new OperationWeatherAssessment(ForecastAvailability.NO_FORECAST, List.of(), null, reason);
    }

    public static OperationWeatherAssessment unavailable(String reason) {
        return new OperationWeatherAssessment(ForecastAvailability.UNAVAILABLE, List.of(), null, reason);
    }

    /** Só é seguro afirmar ausência de risco quando houve previsão de fato. */
    public boolean isSafe() {
        return availability == ForecastAvailability.AVAILABLE && risks.isEmpty();
    }
}
