package com.safralogic.backend.modules.weather.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.infrastructure.cache.CachedWeatherForecastPort;
import com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.OpenMeteoForecastAdapter;

/** O Spring monta o cache de verdade: quem pede a porta de previsão recebe o cache, na frente do provedor. */
class WeatherForecastCacheConfigTest {

    private final OpenMeteoForecastAdapter provider = mock(OpenMeteoForecastAdapter.class);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(WeatherForecastCacheConfig.class)
            .withBean(OpenMeteoProperties.class, () -> new OpenMeteoProperties("http://x", "http://x", 16, 3, 4, 15))
            .withBean(OpenMeteoForecastAdapter.class, () -> provider);

    @Test
    void contextStarts_andThePortInjectedIsTheCacheInFrontOfTheProvider() {
        List<DailyForecast> days = List.of(new DailyForecast(LocalDate.of(2026, 11, 20), 12.0, 0.0, 10, 60.0, 31.0,
                19.0));
        when(provider.findForecast(any())).thenReturn(Optional.of(days));

        runner.run(context -> {
            assertThat(context).hasNotFailed();
            WeatherForecastPort port = context.getBean(WeatherForecastPort.class);
            assertThat(port).isInstanceOf(CachedWeatherForecastPort.class);

            port.findForecast(new Coordinates(-13.45, -56.09));
            port.findForecast(new Coordinates(-13.45, -56.09));

            verify(provider, times(1)).findForecast(any());
        });
    }
}
