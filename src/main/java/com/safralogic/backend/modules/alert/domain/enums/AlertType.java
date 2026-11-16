package com.safralogic.backend.modules.alert.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** O que o alerta avisa. A tela escolhe ícone e texto por este tipo. */
@Getter
@RequiredArgsConstructor
public enum AlertType {
    OVERDUE_OPERATION("Operação atrasada"),
    WEATHER_RISK("Risco climático"),
    SOIL_REPORT_EXPIRED("Laudo de solo vencido");

    private final String description;
}
