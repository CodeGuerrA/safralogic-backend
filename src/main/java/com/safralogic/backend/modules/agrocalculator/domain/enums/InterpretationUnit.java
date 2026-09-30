package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A unidade em que a tabela do manual escreve os limites; o teor é comparado nela. */
@Getter
@RequiredArgsConstructor
public enum InterpretationUnit {

    CMOLC_DM3("cmolc/dm³"),
    MMOLC_DM3("mmolc/dm³"),
    MG_DM3("mg/dm³"),
    PERCENT("%");

    private final String symbol;
}
