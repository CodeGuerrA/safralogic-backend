package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Unidade em que o laboratório expressa os cátions trocáveis.
 *
 * Aceitar as duas não é conveniência: laudos do padrão IAC/SP vêm em
 * mmolc/dm3 e os de MG/Cerrado em cmolc/dm3. Tratar um pelo outro erra a dose
 * de calcário em dez vezes. Todo o cálculo roda em cmolc/dm3.
 */
@Getter
@RequiredArgsConstructor
public enum CationUnit {

    CMOLC_DM3(BigDecimal.ONE),
    MMOLC_DM3(new BigDecimal("0.1"));

    private final BigDecimal factorToCmolcPerDm3;

    public BigDecimal toCmolcPerDm3(BigDecimal value) {
        return value == null ? null : value.multiply(factorToCmolcPerDm3);
    }
}
