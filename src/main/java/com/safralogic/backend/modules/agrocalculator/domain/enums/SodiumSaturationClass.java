package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Interpretação da percentagem de sódio trocável (PST) conforme o Guia Prático
 * para Interpretação de Resultados de Análises de Solo (Embrapa, Documentos
 * 206, 2015): Tabela 4 separa as faixas em < 6%, 6-15% e > 15%, e a Tabela 2
 * fixa o solo sódico a partir de PST >= 15 - daí o limite inclusive.
 *
 * SODIC é alerta, não diagnóstico: a Tabela 2 exige também condutividade
 * elétrica do extrato de saturação, RAS e pH, que a calculadora não recebe.
 */
@Getter
@RequiredArgsConstructor
public enum SodiumSaturationClass {

    NORMAL("Normal (sem indício de sodicidade)"),
    ATTENTION("Atenção: sódio elevado, acompanhar a área"),
    SODIC("Sodicidade provável: confirmar com condutividade elétrica e pH do extrato de saturação");

    private static final BigDecimal ATTENTION_FLOOR = new BigDecimal("6");
    private static final BigDecimal SODIC_FLOOR = new BigDecimal("15");

    private final String description;

    public static SodiumSaturationClass of(BigDecimal sodiumSaturation) {
        if (sodiumSaturation == null) {
            return null;
        }
        if (sodiumSaturation.compareTo(ATTENTION_FLOOR) < 0) {
            return NORMAL;
        }
        return sodiumSaturation.compareTo(SODIC_FLOOR) < 0 ? ATTENTION : SODIC;
    }
}
