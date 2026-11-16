package com.safralogic.backend.modules.alert.domain.model;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;

/** O risco climático achado para uma operação: a gravidade maior entre as regras e o texto delas. */
public record WeatherFinding(AlertSeverity severity, String message) {
}
