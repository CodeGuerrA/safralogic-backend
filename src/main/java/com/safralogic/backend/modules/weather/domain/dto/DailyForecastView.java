package com.safralogic.backend.modules.weather.domain.dto;

import java.time.LocalDate;

/** Previsão de um dia (vento km/h, chuva mm, umidade e probabilidade em %). Nulo é dado ausente, nunca zero. */
public record DailyForecastView(
        LocalDate date,
        Double maxWindSpeedKmh,
        Double precipitationMm,
        Integer precipitationProbabilityPercent,
        Double meanHumidityPercent,
        Double maxTemperatureCelsius,
        Double minTemperatureCelsius) {
}
