package com.safralogic.backend.modules.weather.application.mapper;

import java.util.List;

import com.safralogic.backend.modules.weather.domain.dto.DailyForecastView;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;
import com.safralogic.backend.modules.weather.domain.dto.WeatherAvailability;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskLevel;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskView;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.FarmForecast;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;

/** Domínio do clima para o DTO da fronteira: o modelo fica dentro do módulo e só o DTO atravessa a fachada. */
public final class WeatherViewMapper {

    private WeatherViewMapper() {
    }

    public static OperationWeatherView toView(OperationWeatherAssessment assessment) {
        List<WeatherRiskView> risks = assessment.risks().stream().map(WeatherViewMapper::toView).toList();
        return new OperationWeatherView(WeatherAvailability.valueOf(assessment.availability().name()), risks,
                toView(assessment.forecast()), assessment.reason(), assessment.rulesApplied());
    }

    public static FarmForecastView toView(FarmForecast forecast) {
        return new FarmForecastView(WeatherAvailability.valueOf(forecast.availability().name()), forecast.fetchedAt(),
                forecast.days().stream().map(WeatherViewMapper::toView).toList(), forecast.reason());
    }

    private static WeatherRiskView toView(WeatherRisk risk) {
        return new WeatherRiskView(WeatherRiskLevel.valueOf(risk.level().name()), risk.message());
    }

    private static DailyForecastView toView(DailyForecast day) {
        if (day == null) {
            return null;
        }
        return new DailyForecastView(day.date(), day.maxWindSpeedKmh(), day.precipitationMm(),
                day.precipitationProbabilityPercent(), day.meanHumidityPercent(), day.maxTemperatureCelsius(),
                day.minTemperatureCelsius());
    }
}
