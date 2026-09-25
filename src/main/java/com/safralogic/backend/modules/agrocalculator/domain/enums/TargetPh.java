package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * pH em água que se quer atingir. O manual do RS/SC tabela a dose para três
 * valores de referência, escolhidos conforme a cultura (Tabela 5.1 da 11. ed., 2016).
 */
@Getter
@RequiredArgsConstructor
public enum TargetPh {

    PH_5_5("5,5", 0),
    PH_6_0("6,0", 1),
    PH_6_5("6,5", 2);

    private final String label;
    /** Coluna correspondente na Tabela 5.2. */
    private final int column;
}
