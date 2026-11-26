package com.safralogic.backend.modules.soilanalysis.domain.enums;

import java.math.BigDecimal;

import com.safralogic.backend.shared.util.ExchangeablePotassium;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Miligramas por dm3 equivalentes a 1 cmolc/dm3 de cada cátion trocável:
 * massa molar dividida pela valência, multiplicada por 10. É por isso que a
 * conversão de mg/dm3 não cabe no CationUnit — o fator muda por elemento.
 */
@Getter
@RequiredArgsConstructor
public enum ExchangeableCation {

    CALCIUM(new BigDecimal("200.4")),
    MAGNESIUM(new BigDecimal("121.5")),
    POTASSIUM(ExchangeablePotassium.MG_PER_CMOLC),
    SODIUM(new BigDecimal("229.9")),
    ALUMINUM(new BigDecimal("89.9"));

    private final BigDecimal milligramsPerCmolc;
}
