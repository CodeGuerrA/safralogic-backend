package com.safralogic.backend.modules.weather.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Endpoints do Open-Meteo e limites da consulta.
 *
 * Não há chave de API: o plano gratuito é aberto. Em compensação é de uso
 * não-comercial — ver WeatherForecastPort.
 */
@ConfigurationProperties(prefix = "openmeteo")
public record OpenMeteoProperties(
        String forecastUrl,
        String geocodingUrl,
        int forecastDays,
        int connectTimeoutSeconds,
        int readTimeoutSeconds) {
}
