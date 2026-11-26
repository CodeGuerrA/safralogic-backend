package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;
import java.math.MathContext;

import com.safralogic.backend.shared.util.ExchangeablePotassium;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Unidade em que o laudo traz o potássio. Os cátions (Ca, Mg, Al) saem em cmolc ou mmolc, mas o K de
 * laudos de MG e do Cerrado vem em mg/dm3 (extrator Mehlich-1): digitar esse número como cmolc/dm3
 * multiplica o K por 391 e zera a calagem sem aviso. Sem a unidade informada, vale a dos cátions.
 */
@Getter
@RequiredArgsConstructor
public enum PotassiumUnit {

    MG_DM3("mg/dm³"),
    CMOLC_DM3("cmolc/dm³"),
    MMOLC_DM3("mmolc/dm³");

    private final String symbol;

    public BigDecimal toCmolcPerDm3(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return switch (this) {
            case MG_DM3 -> value.divide(ExchangeablePotassium.MG_PER_CMOLC, MathContext.DECIMAL64);
            case CMOLC_DM3 -> CationUnit.CMOLC_DM3.toCmolcPerDm3(value);
            case MMOLC_DM3 -> CationUnit.MMOLC_DM3.toCmolcPerDm3(value);
        };
    }
}
