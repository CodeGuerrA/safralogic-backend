package com.safralogic.backend.modules.weather.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;

class CachedGeocodingPortTest {

    private final GeocodingPort provider = mock(GeocodingPort.class);
    private final AtomicLong nanos = new AtomicLong();
    private final Ticker ticker = nanos::get;
    private final CachedGeocodingPort cached = new CachedGeocodingPort(provider, Duration.ofHours(24), 100, ticker);
    private final Coordinates sorriso = new Coordinates(-12.54, -55.72);

    @Test
    void sameCityAndState_askTheProviderOnce_evenWithAccentOrCaseDifferences() {
        when(provider.findCoordinates("Sorriso", "MT")).thenReturn(Optional.of(sorriso));
        when(provider.findCoordinates("SORRISO ", "mt")).thenReturn(Optional.of(sorriso));

        assertThat(cached.findCoordinates("Sorriso", "MT")).contains(sorriso);
        assertThat(cached.findCoordinates("SORRISO ", "mt")).contains(sorriso);

        verify(provider, times(1)).findCoordinates("Sorriso", "MT");
    }

    @Test
    void homonymousCitiesInDifferentStates_areNotMixed() {
        when(provider.findCoordinates("Uberlândia", "MG")).thenReturn(Optional.of(sorriso));
        when(provider.findCoordinates("Uberlândia", "PI")).thenReturn(Optional.of(new Coordinates(-7.0, -43.0)));

        assertThat(cached.findCoordinates("Uberlândia", "MG")).contains(sorriso);
        assertThat(cached.findCoordinates("Uberlândia", "PI")).contains(new Coordinates(-7.0, -43.0));
    }

    @Test
    void notFound_isNotCached_soTheNextCallTriesAgain() {
        when(provider.findCoordinates("Sorriso", "MT")).thenReturn(Optional.empty(), Optional.of(sorriso));

        assertThat(cached.findCoordinates("Sorriso", "MT")).isEmpty();
        assertThat(cached.findCoordinates("Sorriso", "MT")).contains(sorriso);
    }

    @Test
    void afterTheTtl_theProviderIsAskedAgain() {
        when(provider.findCoordinates("Sorriso", "MT")).thenReturn(Optional.of(sorriso));

        cached.findCoordinates("Sorriso", "MT");
        nanos.addAndGet(Duration.ofHours(25).toNanos());
        cached.findCoordinates("Sorriso", "MT");

        verify(provider, times(2)).findCoordinates("Sorriso", "MT");
    }
}
