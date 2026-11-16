package com.safralogic.backend.modules.weather.application.facade;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WeatherModuleFacadeImpl implements WeatherModuleFacade {

    private final AssessOperationWeatherService assessService;
    private final OperationWeatherRiskAnalyzer riskAnalyzer;

    @Override
    public OperationWeatherAssessment assessOperation(Long fieldId, OperationType type, LocalDate date, String userId) {
        return assessService.execute(fieldId, type, date, userId);
    }

    @Override
    public boolean hasRule(OperationType type) {
        return riskAnalyzer.hasRule(type);
    }
}
