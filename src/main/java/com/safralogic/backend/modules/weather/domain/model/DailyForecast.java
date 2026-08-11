package com.safralogic.backend.modules.weather.domain.model;

import java.time.LocalDate;

/**
 * Previsão consolidada de um único dia.
 *
 * Unidades fixadas no contrato do domínio para que a regra de risco não precise
 * saber de qual fornecedor o dado veio:
 * vento em km/h, chuva em mm, umidade e probabilidade em %.
 */
public record DailyForecast(
        LocalDate date,
        double maxWindSpeedKmh,
        double precipitationMm,
        int precipitationProbabilityPercent,
        double meanHumidityPercent,
        double maxTemperatureCelsius,
        double minTemperatureCelsius) {
}
