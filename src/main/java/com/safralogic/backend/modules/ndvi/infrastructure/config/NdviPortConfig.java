package com.safralogic.backend.modules.ndvi.infrastructure.config;

import java.time.Duration;
import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;
import com.safralogic.backend.modules.ndvi.domain.service.ReadingAreaCalculator;
import com.safralogic.backend.modules.ndvi.domain.service.SpectralIndexCalculator;
import com.safralogic.backend.modules.ndvi.infrastructure.cache.CachedSatelliteScenePort;
import com.safralogic.backend.modules.ndvi.domain.port.UserQuotaPort;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.PlanetaryComputerAdapter;
import com.safralogic.backend.modules.ndvi.infrastructure.limit.NdviUserQuota;
import org.springframework.beans.factory.annotation.Qualifier;

import lombok.RequiredArgsConstructor;

/**
 * Coloca o cache assíncrono na frente do provedor (bean da porta), monta a cota por usuário e o serviço de domínio, que é Java
 * puro e não leva anotação do Spring.
 */
@Configuration
@RequiredArgsConstructor
public class NdviPortConfig {

    private static final int MAX_SCENE_LISTS = 2_000;
    private static final int MAX_READINGS = 50_000;

    private final NdviProperties properties;

    @Bean
    @Primary
    public SatelliteScenePort cachedSatelliteScenePort(PlanetaryComputerAdapter provider,
            @Qualifier("ndviReadExecutor") Executor readExecutor) {
        return new CachedSatelliteScenePort(provider, readExecutor, Duration.ofHours(properties.sceneCacheHours()), MAX_SCENE_LISTS,
                Duration.ofDays(properties.readingCacheDays()), MAX_READINGS, Ticker.systemTicker());
    }

    @Bean
    public UserQuotaPort ndviUserQuota() {
        return new NdviUserQuota(properties.requestsPerMinutePerUser(), properties.maxReadsInFlightPerUser());
    }

    @Bean
    public ReadingAreaCalculator readingAreaCalculator() {
        return new ReadingAreaCalculator();
    }

    @Bean
    public SpectralIndexCalculator spectralIndexCalculator() {
        return new SpectralIndexCalculator();
    }
}
