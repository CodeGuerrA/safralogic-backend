package com.safralogic.backend.modules.ndvi.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;

class CachedSatelliteScenePortTest {

    private static final LocalDate FROM = LocalDate.of(2026, 5, 1);
    private static final LocalDate TO = LocalDate.of(2026, 8, 1);
    private static final SatelliteScene SCENE = new SatelliteScene("s1", FROM, "05.12");

    private SatelliteScenePort delegate;
    private CachedSatelliteScenePort cache;

    @BeforeEach
    void build() {
        delegate = mock(SatelliteScenePort.class);
        cache = new CachedSatelliteScenePort(delegate, Duration.ofHours(6), 100, Duration.ofDays(7), 100,
                Ticker.systemTicker());
    }

    @Test
    void sceneListIsFetchedOnceForNearbyPoints() {
        when(delegate.findScenes(any(), any(), any())).thenReturn(Optional.of(List.of(SCENE)));

        cache.findScenes(new GeoPoint(-13.452134, -56.089201), FROM, TO);
        cache.findScenes(new GeoPoint(-13.452139, -56.089204), FROM, TO); // 0,5 m ao lado

        verify(delegate, times(1)).findScenes(any(), any(), any());
    }

    @Test
    void providerFailureIsNotCached() {
        when(delegate.readPixel(any(), any())).thenReturn(Optional.empty())
                .thenReturn(Optional.of(new PixelReading(1, 2, 3, 4)));
        GeoPoint point = new GeoPoint(-13.45, -56.08);

        assertThat(cache.readPixel(point, SCENE)).isEmpty();
        assertThat(cache.readPixel(point, SCENE)).isPresent();
        verify(delegate, times(2)).readPixel(any(), any());
    }

    @Test
    void pixelOfASceneIsFetchedOnce() {
        when(delegate.readPixel(any(), any())).thenReturn(Optional.of(new PixelReading(1, 2, 3, 4)));
        GeoPoint point = new GeoPoint(-13.45, -56.08);

        cache.readPixel(point, SCENE);
        cache.readPixel(point, SCENE);

        verify(delegate, times(1)).readPixel(any(), any());
    }
}
