package com.safralogic.backend.modules.weather.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Previsão de vários dias de uma fazenda, para o aparelho guardar e calcular o
 * risco sem sinal. {@code fetchedAt} é o momento em que o provedor foi
 * consultado: o app mostra essa data junto do risco.
 *
 * Mesma regra de {@link OperationWeatherAssessment}: lista vazia só significa
 * "sem dias" quando a disponibilidade diz o porquê.
 */
public record FarmForecast(
        ForecastAvailability availability,
        Instant fetchedAt,
        List<DailyForecast> days,
        String reason) {

    public static FarmForecast available(Instant fetchedAt, List<DailyForecast> days) {
        return new FarmForecast(ForecastAvailability.AVAILABLE, fetchedAt, List.copyOf(days), null);
    }

    public static FarmForecast unavailable(Instant at, String reason) {
        return new FarmForecast(ForecastAvailability.UNAVAILABLE, at, List.of(), reason);
    }
}
