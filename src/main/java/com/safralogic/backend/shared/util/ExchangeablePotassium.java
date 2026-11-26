package com.safralogic.backend.shared.util;

import java.math.BigDecimal;

/**
 * Fonte única da equivalência do potássio trocável: 1 cmolc/dm3 de K corresponde a 391 mg/dm3
 * (39,098 g/mol, carga 1, vezes 10). Os módulos soilanalysis (extração do laudo) e agrocalculator
 * (entrada manual e interpretação) leem este valor, para que a conversão nunca divirja entre eles.
 */
public final class ExchangeablePotassium {

    public static final BigDecimal MG_PER_CMOLC = new BigDecimal("391.0");

    /**
     * Teto plausível do K trocável, em cmolc/dm3: acima dos maiores valores publicados (1,3 em Organossolos).
     * Fonte única do aviso do laudo (PlausibleRange) e da recusa da entrada manual.
     */
    public static final BigDecimal MAX_PLAUSIBLE_CMOLC = new BigDecimal("3");

    private ExchangeablePotassium() {
    }
}
