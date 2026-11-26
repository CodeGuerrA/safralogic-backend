package com.safralogic.backend.modules.weather.application.facade;

import java.time.LocalDate;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;

/** Papel de quem consulta o clima para o usuário (hoje, o assistente). Talhão e fazenda são conferidos pelo dono. */
public interface WeatherAssistantAccess {

    /** Avalia o risco climático de uma operação (talhão, fazenda, coordenada, previsão em cache e regra). */
    OperationWeatherView assessOperation(Long fieldId, OperationType type, LocalDate date, String userId);

    /** Previsão de 16 dias da fazenda; só fazenda da conta do usuário (404 nas demais). */
    FarmForecastView farmForecast(Long farmId, String userId);
}
