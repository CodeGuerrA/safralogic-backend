package com.safralogic.backend.modules.weather.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Endpoints do Open-Meteo e limites da consulta.
 *
 * Não há chave de API: o plano gratuito é aberto. Em compensação é de uso
 * não-comercial — ver WeatherForecastPort.
 *
 * forecastCacheMinutes: por quanto tempo a previsão de uma coordenada é reaproveitada antes de consultar o
 * provedor de novo (os modelos dele se atualizam de hora em hora).
 */
@ConfigurationProperties(prefix = "openmeteo")
public record OpenMeteoProperties(
        String forecastUrl,
        String geocodingUrl,
        int forecastDays,
        int connectTimeoutSeconds,
        int readTimeoutSeconds,
        @DefaultValue("15") int forecastCacheMinutes) {
}
