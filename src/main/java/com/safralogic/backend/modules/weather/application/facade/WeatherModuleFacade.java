package com.safralogic.backend.modules.weather.application.facade;

import java.time.LocalDate;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;

/**
 * Facade do módulo Weather: a entrada que os outros módulos (alertas) usam, sem conhecer os serviços
 * internos nem o analisador de risco.
 */
public interface WeatherModuleFacade {

    /** Avalia o risco climático de uma operação (talhão, fazenda, coordenada, previsão em cache e regra). */
    OperationWeatherAssessment assessOperation(Long fieldId, OperationType type, LocalDate date, String userId);

    /** Se o tipo de operação tem regra de clima; sem regra, "sem risco" não significa nada. */
    boolean hasRule(OperationType type);
}
