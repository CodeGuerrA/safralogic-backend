package com.safralogic.backend.modules.weather.infrastructure.external.openmeteo;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.infrastructure.config.OpenMeteoProperties;
import com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.dto.OpenMeteoForecastResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter do Open-Meteo para o contrato de previsão do domínio.
 *
 * A API devolve arrays paralelos indexados por dia; localizamos a posição da
 * data pedida em {@code time} e lemos as demais listas nesse índice.
 *
 * Data fora da janela devolve vazio — que o chamador traduz em "sem previsão",
 * jamais em "sem risco".
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OpenMeteoForecastAdapter implements WeatherForecastPort {

    private static final String DAILY_VARIABLES = String.join(",",
            "wind_speed_10m_max",
            "precipitation_sum",
            "precipitation_probability_max",
            "relative_humidity_2m_mean",
            "temperature_2m_max",
            "temperature_2m_min");

    private final RestClient weatherRestClient;
    private final OpenMeteoProperties properties;

    @Override
    public Optional<DailyForecast> findDailyForecast(Coordinates coordinates, LocalDate date) {
        return fetch(coordinates).flatMap(response -> extractDay(response, date));
    }

    @Override
    public Optional<List<DailyForecast>> findForecast(Coordinates coordinates) {
        return fetch(coordinates).flatMap(this::extractAllDays).filter(days -> !days.isEmpty());
    }

    private Optional<OpenMeteoForecastResponse> fetch(Coordinates coordinates) {
        // URI em vez de String pelo mesmo motivo do adapter de geocoding: o RestClient
        // re-codifica String tratada como template.
        URI url = UriComponentsBuilder.fromUriString(properties.forecastUrl())
                .queryParam("latitude", coordinates.latitude())
                .queryParam("longitude", coordinates.longitude())
                .queryParam("daily", DAILY_VARIABLES)
                .queryParam("timezone", "auto")
                .queryParam("forecast_days", properties.forecastDays())
                .encode()
                .build()
                .toUri();

        try {
            return Optional.ofNullable(weatherRestClient.get()
                    .uri(url)
                    .retrieve()
                    .body(OpenMeteoForecastResponse.class));
        } catch (Exception e) {
            log.warn("context=forecast, action=fetch, result=failed, error={}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Vazio quando o provedor mandou uma data que não é ISO: resposta que não dá para ler é falha do provedor. */
    private Optional<List<DailyForecast>> extractAllDays(OpenMeteoForecastResponse response) {
        if (response.daily() == null || response.daily().time() == null) {
            return Optional.of(List.of());
        }
        try {
            return Optional.of(response.daily().time().stream()
                    .map(time -> extractDay(response, LocalDate.parse(time)))
                    .flatMap(Optional::stream)
                    .toList());
        } catch (DateTimeParseException e) {
            log.warn("context=forecast, action=parse, result=failed, error={}", e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<DailyForecast> extractDay(OpenMeteoForecastResponse response, LocalDate date) {
        if (response == null || response.daily() == null || response.daily().time() == null) {
            return Optional.empty();
        }

        OpenMeteoForecastResponse.Daily daily = response.daily();
        int index = daily.time().indexOf(date.toString());
        if (index < 0) {
            return Optional.empty();
        }

        return Optional.of(new DailyForecast(
                date,
                valueAt(daily.windSpeedMax(), index),
                valueAt(daily.precipitationSum(), index),
                intAt(daily.precipitationProbabilityMax(), index),
                valueAt(daily.humidityMean(), index),
                valueAt(daily.temperatureMax(), index),
                valueAt(daily.temperatureMin(), index)));
    }

    /**
     * O Open-Meteo pode devolver null numa posição, ou uma lista mais curta, quando a variável falta no
     * modelo. Ausente continua ausente (null): virar 0.0 faria "sem dado de vento" valer "vento 0 km/h".
     */
    private Double valueAt(List<? extends Number> values, int index) {
        if (values == null || index >= values.size() || values.get(index) == null) {
            return null;
        }
        return values.get(index).doubleValue();
    }

    private Integer intAt(List<? extends Number> values, int index) {
        Double value = valueAt(values, index);
        return value == null ? null : value.intValue();
    }
}
