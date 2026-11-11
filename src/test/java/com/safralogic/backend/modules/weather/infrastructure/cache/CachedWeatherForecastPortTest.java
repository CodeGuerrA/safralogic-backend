package com.safralogic.backend.modules.weather.infrastructure.cache;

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
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;

/** O provedor gratuito não é chamado a cada consulta de risco; falha dele nunca fica guardada. */
class CachedWeatherForecastPortTest {

    private static final DailyForecast DAY_20 = new DailyForecast(LocalDate.of(2026, 11, 20), 12.0, 0.0, 10, 60.0,
            31.0, 19.0);
    private static final DailyForecast DAY_21 = new DailyForecast(LocalDate.of(2026, 11, 21), 8.0, 2.0, 70, 80.0,
            28.0, 18.0);
    private static final List<DailyForecast> DAYS = List.of(DAY_20, DAY_21);

    private final WeatherForecastPort provider = mock(WeatherForecastPort.class);
    private final AtomicLong nowNanos = new AtomicLong();
    private final CachedWeatherForecastPort cached = new CachedWeatherForecastPort(provider, Duration.ofMinutes(15),
            100, nowNanos::get);

    @Test
    void secondQueryForTheSameCoordinate_doesNotCallTheProviderAgain() {
        when(provider.findForecast(any())).thenReturn(Optional.of(DAYS));

        cached.findForecast(new Coordinates(-13.4521, -56.0892));
        Optional<List<DailyForecast>> second = cached.findForecast(new Coordinates(-13.4521, -56.0892));

        assertThat(second).contains(DAYS);
        verify(provider, times(1)).findForecast(any());
    }

    @Test
    void coordinatesInTheSameRoundedCell_shareTheEntry_andTheProviderReceivesTheRoundedOne() {
        when(provider.findForecast(any())).thenReturn(Optional.of(DAYS));

        cached.findForecast(new Coordinates(-13.4521, -56.0892));
        cached.findForecast(new Coordinates(-13.4549, -56.0849));

        verify(provider, times(1)).findForecast(new Coordinates(-13.45, -56.09));
    }

    @Test
    void dailyQuery_isServedFromTheSameCachedPayload() {
        when(provider.findForecast(any())).thenReturn(Optional.of(DAYS));

        Optional<DailyForecast> day = cached.findDailyForecast(new Coordinates(-13.45, -56.09),
                LocalDate.of(2026, 11, 21));
        Optional<DailyForecast> outsideWindow = cached.findDailyForecast(new Coordinates(-13.45, -56.09),
                LocalDate.of(2027, 1, 1));

        assertThat(day).contains(DAY_21);
        assertThat(outsideWindow).isEmpty();
        verify(provider, times(1)).findForecast(any());
    }

    @Test
    void afterTheTtl_theProviderIsCalledAgain() {
        when(provider.findForecast(any())).thenReturn(Optional.of(DAYS));

        cached.findForecast(new Coordinates(-13.45, -56.09));
        nowNanos.addAndGet(TimeUnit.MINUTES.toNanos(16));
        cached.findForecast(new Coordinates(-13.45, -56.09));

        verify(provider, times(2)).findForecast(any());
    }

    @Test
    void providerFailure_isNotCached_theNextQueryTriesAgain() {
        when(provider.findForecast(any())).thenReturn(Optional.empty(), Optional.of(DAYS));

        Optional<List<DailyForecast>> first = cached.findForecast(new Coordinates(-13.45, -56.09));
        Optional<List<DailyForecast>> second = cached.findForecast(new Coordinates(-13.45, -56.09));

        assertThat(first).isEmpty();
        assertThat(second).contains(DAYS);
        verify(provider, times(2)).findForecast(any());
    }
}
