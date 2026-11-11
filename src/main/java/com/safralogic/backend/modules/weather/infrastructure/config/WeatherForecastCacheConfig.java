package com.safralogic.backend.modules.weather.infrastructure.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.infrastructure.cache.CachedWeatherForecastPort;
import com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.OpenMeteoForecastAdapter;

import lombok.RequiredArgsConstructor;

/**
 * Coloca o cache na frente do provedor de previsão. É o bean principal da porta: os serviços que pedem
 * WeatherForecastPort recebem o cache, e só ele fala com o adapter do Open-Meteo.
 */
@Configuration
@RequiredArgsConstructor
public class WeatherForecastCacheConfig {

    // Teto de coordenadas guardadas (arredondadas a 2 casas); acima disso o Caffeine descarta as menos usadas.
    private static final int MAX_ENTRIES = 1_000;

    private final OpenMeteoProperties properties;

    @Bean
    @Primary
    public WeatherForecastPort cachedWeatherForecastPort(OpenMeteoForecastAdapter provider) {
        return new CachedWeatherForecastPort(provider, Duration.ofMinutes(properties.forecastCacheMinutes()),
                MAX_ENTRIES, Ticker.systemTicker());
    }
}
