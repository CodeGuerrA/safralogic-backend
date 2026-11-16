package com.safralogic.backend.modules.alert.domain.port;

import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;

/** O risco climático de uma operação agendada, pela regra agronômica que o sistema já tem. */
public interface OperationWeatherPort {

    WeatherCheck check(OperationRef operation);
}
