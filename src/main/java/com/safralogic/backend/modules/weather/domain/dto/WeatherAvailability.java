package com.safralogic.backend.modules.weather.domain.dto;

/** Disponibilidade da previsão, como a fronteira do módulo a conta. "Não sei" nunca é "sem risco". */
public enum WeatherAvailability {
    AVAILABLE,
    NO_FORECAST,
    UNAVAILABLE
}
