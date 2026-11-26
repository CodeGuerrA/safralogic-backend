package com.safralogic.backend.modules.weather.application.facade;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Facade do módulo Weather: a entrada que os outros módulos (alertas) usam, sem conhecer os serviços
 * internos nem o analisador de risco.
 */
public interface WeatherModuleFacade extends WeatherAssistantAccess {

    /** Se o tipo de operação tem regra de clima; sem regra, "sem risco" não significa nada. */
    boolean hasRule(OperationType type);
}
