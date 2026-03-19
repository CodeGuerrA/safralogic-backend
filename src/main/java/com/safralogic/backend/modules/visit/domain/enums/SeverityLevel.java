package com.safralogic.backend.modules.visit.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * ENUM: Nível de incidência ou severidade de um diagnóstico em uma visita.
 */
@Getter
@RequiredArgsConstructor
public enum SeverityLevel {
    LEVE("LEVE"),
    MODERADO("MODERADO"),
    SEVERO("SEVERO");

    private final String code;
}
