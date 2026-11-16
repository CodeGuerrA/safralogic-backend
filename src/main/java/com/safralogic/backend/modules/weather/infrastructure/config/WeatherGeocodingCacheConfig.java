package com.safralogic.backend.modules.weather.infrastructure.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;
import com.safralogic.backend.modules.weather.infrastructure.cache.CachedGeocodingPort;
import com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.OpenMeteoGeocodingAdapter;

/** Coloca o cache na frente do geocoding; é o bean principal da porta, e só ele fala com o adapter do Open-Meteo. */
@Configuration
public class WeatherGeocodingCacheConfig {

    // Cidade não muda de lugar: um dia basta para a rotina diária e não guarda dado velho por muito tempo.
    private static final Duration TTL = Duration.ofHours(24);
    private static final int MAX_ENTRIES = 5_600;

    @Bean
    @Primary
    public GeocodingPort cachedGeocodingPort(OpenMeteoGeocodingAdapter provider) {
        return new CachedGeocodingPort(provider, TTL, MAX_ENTRIES, Ticker.systemTicker());
    }
}
