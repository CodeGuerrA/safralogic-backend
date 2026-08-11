package com.safralogic.backend.modules.weather.domain.model;

/**
 * Gravidade de um risco climático sobre a operação agrícola.
 */
public enum RiskLevel {
    /** Compromete a operação: deriva, lavagem do produto, grão úmido. */
    HIGH,
    /** Reduz a eficiência sem inviabilizar: evaporação, solo encharcado. */
    MEDIUM
}
