package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Unidade em que o laboratório expressa os cátions trocáveis.
 *
 * Aceitar as duas não é conveniência: laudos do padrão IAC/SP vêm em
 * mmolc/dm3 e os de MG/Cerrado em cmolc/dm3. Tratar um pelo outro erra a dose
 * de calcário em dez vezes. Todo o cálculo roda em cmolc/dm3; só o limite de um
 * manual escrito em mmolc/dm3 (o cálcio do gesso no Boletim 100) se compara na
 * unidade dele, para a fita mostrar o número como o manual o escreve.
 */
@Getter
@RequiredArgsConstructor
public enum CationUnit {

    CMOLC_DM3(BigDecimal.ONE, "cmolc/dm³"),
    MMOLC_DM3(new BigDecimal("0.1"), "mmolc/dm³");

    private final BigDecimal factorToCmolcPerDm3;
    /** Como a unidade aparece para o agrônomo (fita e justificativas). */
    private final String symbol;

    public BigDecimal toCmolcPerDm3(BigDecimal value) {
        return value == null ? null : value.multiply(factorToCmolcPerDm3);
    }

    /** Volta de cmolc/dm3 para esta unidade: o limite de um manual se lê na unidade dele. */
    public BigDecimal fromCmolcPerDm3(BigDecimal value) {
        return value == null ? null : value.divide(factorToCmolcPerDm3);
    }
}
