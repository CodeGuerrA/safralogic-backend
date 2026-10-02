package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Unidade do teor de argila no laudo. A fórmula da gessagem é escrita em
 * porcentagem, mas o padrão Embrapa de expressão de resultado é g/kg.
 */
@Getter
@RequiredArgsConstructor
public enum ClayUnit {

    PERCENT(BigDecimal.ONE),
    G_KG(new BigDecimal("0.1"));

    private final BigDecimal factorToPercent;

    public BigDecimal toPercent(BigDecimal value) {
        return value == null ? null : value.multiply(factorToPercent);
    }

    /** O Boletim 100 escreve a dose de gesso sobre a argila em g/kg. */
    public BigDecimal toGramsPerKilogram(BigDecimal value) {
        return value == null ? null : toPercent(value).multiply(BigDecimal.TEN);
    }
}
