package com.safralogic.backend.modules.weather.domain.dto;

/** Um risco identificado, com a mensagem pronta para quem lê. */
public record WeatherRiskView(WeatherRiskLevel level, String message) {
}
