package com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Resposta de /v1/forecast. O Open-Meteo devolve arrays paralelos: a posição N
 * de cada lista corresponde ao dia da posição N de {@code time}.
 */
public record OpenMeteoForecastResponse(Daily daily) {

    public record Daily(
            List<String> time,
            @JsonProperty("wind_speed_10m_max") List<Double> windSpeedMax,
            @JsonProperty("precipitation_sum") List<Double> precipitationSum,
            @JsonProperty("precipitation_probability_max") List<Integer> precipitationProbabilityMax,
            @JsonProperty("relative_humidity_2m_mean") List<Double> humidityMean,
            @JsonProperty("temperature_2m_max") List<Double> temperatureMax,
            @JsonProperty("temperature_2m_min") List<Double> temperatureMin) {
    }
}
