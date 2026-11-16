package com.safralogic.backend.modules.ndvi.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.BandMeans;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.service.ReadingAreaCalculator;
import com.safralogic.backend.modules.ndvi.infrastructure.external.SatelliteSceneProvider;

class CachedSatelliteScenePortTest {

    private static final LocalDate FROM = LocalDate.of(2026, 5, 3);
    private static final LocalDate TO = LocalDate.of(2026, 8, 20);
    private static final SatelliteScene SCENE = new SatelliteScene("s1", FROM, "05.12");
    private static final GeoPoint POINT = new GeoPoint(-13.45, -56.08);
    private static final ReadingArea AREA = new ReadingAreaCalculator().around(POINT, new BigDecimal("120"));
    private static final AreaReading READING = new AreaReading(new BandMeans(1, 2, 3), new BandMeans(1, 2, 3), 4, 5);

    private SatelliteSceneProvider provider;
    private final Executor direct = Runnable::run;
    private ThreadPoolExecutor pool;

    @BeforeEach
    void build() {
        provider = mock(SatelliteSceneProvider.class);
    }

    @AfterEach
    void stop() {
        if (pool != null) {
            pool.shutdownNow();
        }
    }

    private CachedSatelliteScenePort cacheOn(Executor executor) {
        return new CachedSatelliteScenePort(provider, executor, Duration.ofHours(6), 100, Duration.ofDays(7), 100,
                Ticker.systemTicker());
    }

    @Test
    void sceneListIsFetchedOnceForNearbyPoints() throws Exception {
        when(provider.findScenes(any(), any(), any())).thenReturn(Optional.of(List.of(SCENE)));
        CachedSatelliteScenePort cache = cacheOn(direct);

        cache.findScenes(new GeoPoint(-13.452134, -56.089201), FROM, TO).get();
        cache.findScenes(new GeoPoint(-13.452139, -56.089204), FROM, TO).get(); // 0,5 m ao lado

        verify(provider, times(1)).findScenes(any(), any(), any());
    }

    @Test
    void catalogIsQueriedByWholeMonths_soTwoDaysOfTheSameMonthShareTheEntry() throws Exception {
        when(provider.findScenes(any(), any(), any())).thenReturn(Optional.of(List.of(SCENE)));
        CachedSatelliteScenePort cache = cacheOn(direct);

        cache.findScenes(POINT, LocalDate.of(2026, 5, 3), LocalDate.of(2026, 8, 20)).get();
        cache.findScenes(POINT, LocalDate.of(2026, 5, 4), LocalDate.of(2026, 8, 21)).get();

        verify(provider, times(1)).findScenes(any(), eq(LocalDate.of(2026, 5, 1)), eq(LocalDate.of(2026, 8, 31)));
    }

    @Test
    void providerFailureIsNotCached() throws Exception {
        when(provider.readArea(any(), any())).thenReturn(Optional.empty())
                .thenReturn(Optional.of(READING));
        CachedSatelliteScenePort cache = cacheOn(direct);

        assertThat(cache.readArea(AREA, SCENE).get()).isEmpty();
        assertThat(cache.readArea(AREA, SCENE).get()).isPresent();
        verify(provider, times(2)).readArea(any(), any());
    }

    @Test
    void pixelOfASceneIsFetchedOnce() throws Exception {
        when(provider.readArea(any(), any())).thenReturn(Optional.of(READING));
        CachedSatelliteScenePort cache = cacheOn(direct);

        cache.readArea(AREA, SCENE).get();
        cache.readArea(AREA, SCENE).get();

        verify(provider, times(1)).readArea(any(), any());
    }

    @Test
    void sceneStillInFlight_isNotSubmittedAgain() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        when(provider.readArea(any(), any())).thenAnswer(call -> {
            release.await(5, TimeUnit.SECONDS);
            return Optional.of(READING);
        });
        pool = new ThreadPoolExecutor(1, 1, 1, TimeUnit.MINUTES, new ArrayBlockingQueue<>(5));
        CachedSatelliteScenePort cache = cacheOn(pool);

        CompletableFuture<Optional<AreaReading>> first = cache.readArea(AREA, SCENE);
        CompletableFuture<Optional<AreaReading>> second = cache.readArea(AREA, SCENE);
        release.countDown();

        assertThat(first.get(5, TimeUnit.SECONDS)).isPresent();
        assertThat(second.get(5, TimeUnit.SECONDS)).isPresent();
        verify(provider, times(1)).readArea(any(), any());
    }

    @Test
    void fullQueue_isAPendingFutureNeverAnException_andIsNotCached() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        when(provider.readArea(any(), any())).thenAnswer(call -> {
            release.await(5, TimeUnit.SECONDS);
            return Optional.of(READING);
        });
        // 1 thread, fila de 1: o terceiro pedido é recusado na hora, de forma síncrona.
        pool = new ThreadPoolExecutor(1, 1, 1, TimeUnit.MINUTES, new ArrayBlockingQueue<>(1));
        CachedSatelliteScenePort cache = cacheOn(pool);

        cache.readArea(AREA, new SatelliteScene("a", FROM, "05.12"));
        cache.readArea(AREA, new SatelliteScene("b", FROM, "05.12"));
        CompletableFuture<Optional<AreaReading>> rejected = cache.readArea(AREA,
                new SatelliteScene("c", FROM, "05.12"));

        assertThat(rejected).isCompletedExceptionally();
        assertThat(rejected).failsWithin(1, TimeUnit.SECONDS).withThrowableThat()
                .isInstanceOf(ExecutionException.class).withCauseInstanceOf(RejectedExecutionException.class);

        release.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        // Terminou com exceção: não ficou guardado, a próxima tentativa chega ao provedor.
        assertThat(cacheOn(direct).readArea(AREA, new SatelliteScene("c", FROM, "05.12")).get()).isPresent();
    }

    @Test
    void sameSquareOfNearbyPoints_isReadOnce() throws Exception {
        when(provider.readArea(any(), any())).thenReturn(Optional.of(READING));
        CachedSatelliteScenePort cache = cacheOn(direct);
        ReadingAreaCalculator calculator = new ReadingAreaCalculator();

        cache.readArea(calculator.around(new GeoPoint(-13.452134, -56.089201), new BigDecimal("120")), SCENE).get();
        cache.readArea(calculator.around(new GeoPoint(-13.452139, -56.089204), new BigDecimal("120")), SCENE).get();

        verify(provider, times(1)).readArea(any(), any());
    }

    @Test
    void squaresOfDifferentSides_areDifferentReadings() throws Exception {
        when(provider.readArea(any(), any())).thenReturn(Optional.of(READING));
        CachedSatelliteScenePort cache = cacheOn(direct);
        ReadingAreaCalculator calculator = new ReadingAreaCalculator();

        // o talhão foi editado de 120 ha para 0,5 ha: o quadrado encolheu, a leitura antiga não vale
        cache.readArea(calculator.around(POINT, new BigDecimal("120")), SCENE).get();
        cache.readArea(calculator.around(POINT, new BigDecimal("0.5")), SCENE).get();

        verify(provider, times(2)).readArea(any(), any());
    }
}
