package com.safralogic.backend.modules.weather.domain.model;

import java.util.List;

/**
 * Resultado da avaliação climática de uma operação agendada.
 *
 * O campo {@code availability} é o que impede a leitura errada: só faz sentido
 * interpretar {@code risks} vazio como "pode operar" quando a previsão está
 * AVAILABLE. O {@code rulesApplied} fecha a outra brecha: tipo de operação sem
 * regra (adubação, calagem, outro) também devolve {@code risks} vazio, e isso não
 * é "condições favoráveis", é "nada foi avaliado".
 */
public record OperationWeatherAssessment(
        ForecastAvailability availability,
        List<WeatherRisk> risks,
        DailyForecast forecast,
        String reason,
        boolean rulesApplied) {

    public static OperationWeatherAssessment assessed(List<WeatherRisk> risks, DailyForecast forecast) {
        return new OperationWeatherAssessment(ForecastAvailability.AVAILABLE, risks, forecast, null, true);
    }

    /** Há previsão, mas o tipo de operação não tem regra: a ausência de riscos não diz nada. */
    public static OperationWeatherAssessment assessedWithoutRule(DailyForecast forecast) {
        return new OperationWeatherAssessment(ForecastAvailability.AVAILABLE, List.of(), forecast, null, false);
    }

    public static OperationWeatherAssessment noForecast(String reason) {
        return new OperationWeatherAssessment(ForecastAvailability.NO_FORECAST, List.of(), null, reason, false);
    }

    public static OperationWeatherAssessment unavailable(String reason) {
        return new OperationWeatherAssessment(ForecastAvailability.UNAVAILABLE, List.of(), null, reason, false);
    }

    /** Só é seguro afirmar ausência de risco quando houve previsão de fato e uma regra foi aplicada. */
    public boolean isSafe() {
        return availability == ForecastAvailability.AVAILABLE && rulesApplied && risks.isEmpty();
    }
}
