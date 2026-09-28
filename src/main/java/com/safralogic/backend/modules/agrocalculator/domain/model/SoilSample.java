package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.math.MathContext;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;

/**
 * Teores trocáveis de uma amostra de solo, já normalizados para cmolc/dm3.
 *
 * O record valida na construção para que nenhum cálculo receba amostra
 * inválida, e expõe os índices do complexo sortivo em precisão plena - o
 * arredondamento é decidido por quem monta a resposta, não aqui.
 * Sódio e alumínio são opcionais: o primeiro raramente aparece fora de solos
 * salinos e o segundo não vem separado nos laudos que determinam H+Al junto.
 */
public record SoilSample(
        BigDecimal calcium,
        BigDecimal magnesium,
        BigDecimal potassium,
        BigDecimal sodium,
        BigDecimal aluminum,
        BigDecimal potentialAcidity,
        CationUnit unit) {

    /** Ponteiro curto da fonte das fórmulas do complexo sortivo, usado na fita de cálculo. */
    public static final String SOURCE_REFERENCE = "Manual de Métodos de Análise de Solo (Embrapa, 2017)";

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public SoilSample {
        unit = unit == null ? CationUnit.CMOLC_DM3 : unit;
        requirePresentAndNotNegative(calcium, "calcium");
        requirePresentAndNotNegative(magnesium, "magnesium");
        requirePresentAndNotNegative(potassium, "potassium");
        requirePresentAndNotNegative(potentialAcidity, "potentialAcidity");
        requireNotNegativeWhenPresent(sodium, "sodium");
        requireNotNegativeWhenPresent(aluminum, "aluminum");
    }

    public BigDecimal sumOfBases() {
        return inCmolc(calcium)
                .add(inCmolc(magnesium))
                .add(inCmolc(potassium))
                .add(sodium == null ? BigDecimal.ZERO : inCmolc(sodium));
    }

    /** CTC efetiva (t) - nula quando o laudo não separa o Al trocável. */
    public BigDecimal effectiveCec() {
        return aluminum == null ? null : sumOfBases().add(inCmolc(aluminum));
    }

    /** Acidez potencial (H+Al) em cmolc/dm3, a unidade das contas. */
    public BigDecimal potentialAcidityInCmolc() {
        return inCmolc(potentialAcidity);
    }

    /** CTC total a pH 7,0 (T). */
    public BigDecimal totalCec() {
        return sumOfBases().add(potentialAcidityInCmolc());
    }

    public BigDecimal baseSaturation() {
        BigDecimal totalCec = totalCec();
        if (totalCec.signum() == 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_ZERO_TOTAL_CEC,
                    "CTC total igual a zero: saturação por bases indefinida");
        }
        return sumOfBases().multiply(ONE_HUNDRED).divide(totalCec, PRECISION);
    }

    public BigDecimal aluminumSaturation() {
        BigDecimal effectiveCec = effectiveCec();
        if (effectiveCec == null || effectiveCec.signum() == 0) {
            return null;
        }
        return inCmolc(aluminum).multiply(ONE_HUNDRED).divide(effectiveCec, PRECISION);
    }

    /**
     * PST - percentagem de sódio trocável, sobre a CTC potencial. Nula quando o
     * laudo não informa o sódio: ausência de dado, não sodicidade zero.
     */
    public BigDecimal sodiumSaturation() {
        if (sodium == null) {
            return null;
        }
        BigDecimal totalCec = totalCec();
        if (totalCec.signum() == 0) {
            return null;
        }
        return inCmolc(sodium).multiply(ONE_HUNDRED).divide(totalCec, PRECISION);
    }

    private BigDecimal inCmolc(BigDecimal value) {
        return unit.toCmolcPerDm3(value);
    }

    private static void requirePresentAndNotNegative(BigDecimal value, String field) {
        if (value == null) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Teor obrigatório ausente: " + field);
        }
        requireNotNegativeWhenPresent(value, field);
    }

    private static void requireNotNegativeWhenPresent(BigDecimal value, String field) {
        if (value != null && value.signum() < 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "Teor negativo não é válido em análise de solo: " + field);
        }
    }
}
