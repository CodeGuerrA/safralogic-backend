package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.math.MathContext;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;

/**
 * Como o calcário vai ser aplicado: até que profundidade é incorporado (PF, cm)
 * e que fração da superfície recebe o produto (SC, %).
 *
 * A necessidade de calagem (NC) dos manuais vale para a camada de 0-20 cm em
 * área total. A quantidade a aplicar se ajusta pela regra da 5ª Aproximação
 * (CFSEMG, 1999, cap. 8): QC = NC × SC/100 × PF/20 × 100/PRNT. Aqui entram só
 * SC e PF: o PRNT já corrige a NC nas calculadoras, e aplicá-lo de novo contaria
 * o fator duas vezes. O manual RS/SC 2016 (cap. 3) usa a mesma proporção para
 * 0-30 cm (1,5 × a dose de 0-20 cm).
 *
 * Os limites (5 a 40 cm; 1 a 100 %) são guarda do sistema, não norma: cobrem a
 * aplicação superficial (5 cm) e a incorporação profunda de perenes, e barram
 * erro de digitação. Os fatores ficam em precisão plena; arredonda-se só a dose.
 */
public record LimeApplication(BigDecimal incorporationDepthCm, BigDecimal coveredSurfacePercent) {

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal REFERENCE_DEPTH_CM = new BigDecimal("20");
    private static final BigDecimal FULL_AREA_PERCENT = new BigDecimal("100");
    private static final BigDecimal MIN_DEPTH_CM = new BigDecimal("5");
    private static final BigDecimal MAX_DEPTH_CM = new BigDecimal("40");
    private static final BigDecimal MIN_SURFACE_PERCENT = BigDecimal.ONE;

    /** Profundidade e superfície ausentes valem a referência dos manuais: 0-20 cm, área total. */
    public static LimeApplication of(BigDecimal incorporationDepthCm, BigDecimal coveredSurfacePercent) {
        BigDecimal depth = incorporationDepthCm == null ? REFERENCE_DEPTH_CM : incorporationDepthCm;
        BigDecimal surface = coveredSurfacePercent == null ? FULL_AREA_PERCENT : coveredSurfacePercent;
        requireWithin(depth, MIN_DEPTH_CM, MAX_DEPTH_CM,
                "Profundidade de incorporação fora da faixa de 5 a 40 cm: " + depth);
        requireWithin(surface, MIN_SURFACE_PERCENT, FULL_AREA_PERCENT,
                "Superfície coberta fora da faixa de 1 a 100 %: " + surface);
        return new LimeApplication(depth, surface);
    }

    public static LimeApplication standard() {
        return of(null, null);
    }

    public BigDecimal depthFactor() {
        return incorporationDepthCm.divide(REFERENCE_DEPTH_CM, PRECISION);
    }

    public BigDecimal surfaceFactor() {
        return coveredSurfacePercent.divide(FULL_AREA_PERCENT, PRECISION);
    }

    /** NC de referência (0-20 cm, área total) → quantidade a aplicar, sem arredondar. */
    public BigDecimal apply(BigDecimal referenceDose) {
        return referenceDose.multiply(surfaceFactor(), PRECISION).multiply(depthFactor(), PRECISION);
    }

    public boolean shallowerThanReference() {
        return incorporationDepthCm.compareTo(REFERENCE_DEPTH_CM) < 0;
    }

    private static void requireWithin(BigDecimal value, BigDecimal min, BigDecimal max, String message) {
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE, message);
        }
    }
}
