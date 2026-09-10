package com.safralogic.backend.modules.agrocalculator.domain.enums;

/**
 * UNDETERMINED existe para não transformar ausência de amostragem
 * subsuperficial em "não precisa de gesso" — sem o dado, não há critério.
 */
public enum GypsumRecommendation {

    RECOMMENDED,
    NOT_RECOMMENDED,
    UNDETERMINED
}
