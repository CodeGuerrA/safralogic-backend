package com.safralogic.backend.modules.weather.infrastructure.cache;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.infrastructure.config.OpenMeteoProperties;
import com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.OpenMeteoForecastAdapter;

/**
 * Cache-aside da previsão na frente do provedor gratuito, para que cada consulta de risco não vire uma
 * chamada externa.
 *
 * <p>Chave: a coordenada arredondada a 2 casas (cerca de 1,1 km, abaixo da resolução dos modelos do
 * provedor). A consulta ao provedor também usa a coordenada arredondada, para que o valor guardado seja
 * o mesmo, qualquer que seja a fazenda vizinha que o pediu primeiro. Não leva dono na chave porque o valor
 * é previsão pública por lugar; a posse da fazenda é conferida antes, nos serviços.
 *
 * <p>Só guarda resposta com dias: falha do provedor (vazio) não é guardada, então a próxima consulta tenta
 * de novo, e "não sei" nunca vira "sem risco" por ficar em cache. O {@code get} do Caffeine é atômico por
 * chave, então uma entrada vencida é recarregada por uma chamada só (sem estouro de requisições).
 */
@Component
@Primary
public class CachedWeatherForecastPort implements WeatherForecastPort {

    private static final int MAX_ENTRIES = 1_000;
    private static final double ROUNDING_FACTOR = 100.0;

    private final WeatherForecastPort delegate;
    private final Cache<Coordinates, List<DailyForecast>> cache;

    public CachedWeatherForecastPort(OpenMeteoForecastAdapter delegate, OpenMeteoProperties properties) {
        this(delegate, Duration.ofMinutes(properties.forecastCacheMinutes()), MAX_ENTRIES, Ticker.systemTicker());
    }

    CachedWeatherForecastPort(WeatherForecastPort delegate, Duration ttl, int maxEntries, Ticker ticker) {
        this.delegate = delegate;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .maximumSize(maxEntries)
                .ticker(ticker)
                .build();
    }

    @Override
    public Optional<DailyForecast> findDailyForecast(Coordinates coordinates, LocalDate date) {
        return findForecast(coordinates).flatMap(days -> days.stream()
                .filter(day -> day.date().equals(date))
                .findFirst());
    }

    @Override
    public Optional<List<DailyForecast>> findForecast(Coordinates coordinates) {
        Coordinates key = rounded(coordinates);
        return Optional.ofNullable(cache.get(key, k -> delegate.findForecast(k)
                .filter(days -> !days.isEmpty())
                .orElse(null)));
    }

    private static Coordinates rounded(Coordinates coordinates) {
        return new Coordinates(round(coordinates.latitude()), round(coordinates.longitude()));
    }

    private static double round(double value) {
        return Math.round(value * ROUNDING_FACTOR) / ROUNDING_FACTOR;
    }
}
