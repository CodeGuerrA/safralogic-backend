package com.safralogic.backend.modules.weather.domain.model;

import java.time.LocalDate;

/**
 * Previsão consolidada de um único dia.
 *
 * Unidades fixadas no contrato do domínio para que a regra de risco não precise
 * saber de qual fornecedor o dado veio:
 * vento em km/h, chuva em mm, umidade e probabilidade em %.
 *
 * Os valores são nulos quando o provedor não trouxe o dado: ausente não é zero. Quem aplica regra confere
 * antes (OperationWeatherRiskAnalyzer.missingVariables).
 */
public record DailyForecast(
        LocalDate date,
        Double maxWindSpeedKmh,
        Double precipitationMm,
        Integer precipitationProbabilityPercent,
        Double meanHumidityPercent,
        Double maxTemperatureCelsius,
        Double minTemperatureCelsius) {
}
