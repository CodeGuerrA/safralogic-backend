package com.safralogic.backend.modules.weather.application.facade;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.mapper.WeatherViewMapper;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
import com.safralogic.backend.modules.weather.application.service.GetFarmForecastService;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WeatherModuleFacadeImpl implements WeatherModuleFacade {

    private final AssessOperationWeatherService assessService;
    private final GetFarmForecastService forecastService;
    private final OperationWeatherRiskAnalyzer riskAnalyzer;

    @Override
    public OperationWeatherView assessOperation(Long fieldId, OperationType type, LocalDate date, String userId) {
        return WeatherViewMapper.toView(assessService.execute(fieldId, type, date, userId));
    }

    @Override
    public FarmForecastView farmForecast(Long farmId, String userId) {
        return WeatherViewMapper.toView(forecastService.execute(farmId, userId));
    }

    @Override
    public boolean hasRule(OperationType type) {
        return riskAnalyzer.hasRule(type);
    }
}
