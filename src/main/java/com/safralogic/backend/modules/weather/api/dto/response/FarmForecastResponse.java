package com.safralogic.backend.modules.weather.api.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.FarmForecast;
import com.safralogic.backend.modules.weather.domain.model.ForecastAvailability;

import io.swagger.v3.oas.annotations.media.Schema;

/** Contrato HTTP da previsão por fazenda. Os nomes dos campos do dia seguem {@link OperationWeatherResponse}. */
public record FarmForecastResponse(
        Long farmId,
        @Schema(description = "AVAILABLE ou UNAVAILABLE") ForecastAvailability availability,
        @Schema(description = "Momento em que o provedor foi consultado") Instant fetchedAt,
        @Schema(description = "Motivo, quando não há previsão") String reason,
        List<Day> days) {

    /** Os números são nulos quando o provedor não trouxe o dado daquele dia. */
    public record Day(
            LocalDate date,
            Double windSpeedKmh,
            Double precipitationMm,
            Integer precipitationProbabilityPercent,
            Double humidityPercent,
            Double maxTemperatureCelsius,
            Double minTemperatureCelsius) {

        static Day from(DailyForecast f) {
            return new Day(f.date(), f.maxWindSpeedKmh(), f.precipitationMm(), f.precipitationProbabilityPercent(),
                    f.meanHumidityPercent(), f.maxTemperatureCelsius(), f.minTemperatureCelsius());
        }
    }

    public static FarmForecastResponse from(Long farmId, FarmForecast forecast) {
        return new FarmForecastResponse(farmId, forecast.availability(), forecast.fetchedAt(), forecast.reason(),
                forecast.days().stream().map(Day::from).toList());
    }
}
