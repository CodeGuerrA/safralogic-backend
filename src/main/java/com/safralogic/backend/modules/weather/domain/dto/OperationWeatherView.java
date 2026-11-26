package com.safralogic.backend.modules.weather.domain.dto;

import java.util.List;

/**
 * Avaliação climática de uma operação, como sai da fachada do módulo. {@code risks} vazio só significa "pode operar"
 * quando {@link #isSafe()} é verdadeiro: sem previsão ou sem regra para o tipo, nada foi avaliado.
 */
public record OperationWeatherView(
        WeatherAvailability availability,
        List<WeatherRiskView> risks,
        DailyForecastView forecast,
        String reason,
        boolean rulesApplied) {

    public boolean isSafe() {
        return availability == WeatherAvailability.AVAILABLE && rulesApplied && risks.isEmpty();
    }
}
