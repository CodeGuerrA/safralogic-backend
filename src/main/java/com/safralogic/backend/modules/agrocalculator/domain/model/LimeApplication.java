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
 * área total. A quantidade a aplicar se ajusta por QC = NC × SC/100 × PF/20
 * (Embrapa, Recomendações de calagem e adubação para abacaxi, acerola, banana,
 * citros, mamão, mandioca, manga e maracujá, 2021, cap. 9, p. 170 — onde a NC já
 * vem dividida pelo PRNT; mesma regra da 5ª Aproximação, CFSEMG, 1999, cap. 8,
 * que escreve × 100/PRNT porque lá a NC é para PRNT 100%). Aqui entram só SC e
 * PF: o PRNT já corrige a NC nas calculadoras, e aplicá-lo de novo contaria o
 * fator duas vezes. O manual RS/SC 2016 (cap. 3) usa a mesma proporção para
 * 0-30 cm (1,5 × a dose de 0-20 cm).
 *
 * Limites: o mínimo de 5 cm é o que o calcário em superfície atinge sem
 * incorporação (Embrapa, 2021, cap. 9, p. 170: "normalmente, de 5 cm a 10 cm");
 * o máximo de 40 cm cobre a incorporação profunda de perenes (0-30 cm no manual
 * RS/SC) com folga e é guarda do sistema, não norma, como a faixa de 1 a 100 %
 * da superfície. Os fatores ficam em precisão plena; arredonda-se só a dose.
 */
public record LimeApplication(BigDecimal incorporationDepthCm, BigDecimal coveredSurfacePercent) {

    /** Ponteiro curto da fonte do ajuste, usado na fita de cálculo. */
    public static final String SOURCE_REFERENCE = "Embrapa (2021), cap. 9; 5ª Aproximação (1999)";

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

    /**
     * Quantidade a aplicar a partir da NC escrita como fração (numerador /
     * denominador), em uma divisão só: (numerador × SC × PF) / (denominador × 100 × 20).
     * Multiplicar a NC já dividida pelos fatores passava por dízimas (100/PRNT,
     * SC/100) cortadas em 16 dígitos, e num empate exato o corte decidia o lado do
     * arredondamento no lugar da NBR 5891 (3,125 saía 3,13 em vez de 3,12).
     */
    public BigDecimal apply(BigDecimal doseNumerator, BigDecimal doseDenominator) {
        return doseNumerator.multiply(coveredSurfacePercent).multiply(incorporationDepthCm)
                .divide(doseDenominator.multiply(FULL_AREA_PERCENT).multiply(REFERENCE_DEPTH_CM), PRECISION);
    }

    /** 0-20 cm em área total: a dose aplicada é a própria NC, sem passo de ajuste. */
    public boolean matchesReference() {
        return incorporationDepthCm.compareTo(REFERENCE_DEPTH_CM) == 0
                && coveredSurfacePercent.compareTo(FULL_AREA_PERCENT) == 0;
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
