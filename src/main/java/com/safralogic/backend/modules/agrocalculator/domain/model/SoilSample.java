package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PotassiumUnit;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.shared.util.ExchangeablePotassium;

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

    /**
     * Amostra digitada à mão. O potássio entra na unidade própria (mg/dm3 nos laudos de MG e do Cerrado) e
     * é guardado na unidade dos demais teores; sem unidade própria, vale a dos demais. Acima do teto
     * plausível a amostra é recusada: um K desses é quase sempre mg/dm3 digitado como cmolc/dm3.
     */
    public static SoilSample ofManualEntry(BigDecimal calcium, BigDecimal magnesium, BigDecimal potassium,
            PotassiumUnit potassiumUnit, BigDecimal sodium, BigDecimal aluminum, BigDecimal potentialAcidity,
            CationUnit unit) {
        CationUnit cationUnit = unit == null ? CationUnit.CMOLC_DM3 : unit;
        BigDecimal potassiumInCmolc = potassiumUnit == null
                ? cationUnit.toCmolcPerDm3(potassium)
                : potassiumUnit.toCmolcPerDm3(potassium);
        requirePlausiblePotassium(potassiumInCmolc);
        BigDecimal potassiumInSampleUnit = potassiumUnit == null
                ? potassium
                : cationUnit.fromCmolcPerDm3(potassiumInCmolc);
        return new SoilSample(calcium, magnesium, potassiumInSampleUnit, sodium, aluminum, potentialAcidity, unit);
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
            throw new AgroCalculationInputException(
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

    private static void requirePlausiblePotassium(BigDecimal potassiumInCmolc) {
        BigDecimal ceiling = ExchangeablePotassium.MAX_PLAUSIBLE_CMOLC;
        if (potassiumInCmolc == null || potassiumInCmolc.compareTo(ceiling) <= 0) {
            return;
        }
        throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                "Potássio de " + potassiumInCmolc.setScale(2, RoundingMode.HALF_EVEN).toPlainString()
                        + " cmolc/dm³ acima do plausível (máximo " + ceiling.toPlainString() + " cmolc/dm³, ou "
                        + ceiling.multiply(ExchangeablePotassium.MG_PER_CMOLC).setScale(0, RoundingMode.HALF_EVEN)
                                .toPlainString()
                        + " mg/dm³). Se o laudo traz o potássio em mg/dm³, informe a unidade do potássio.");
    }

    private BigDecimal inCmolc(BigDecimal value) {
        return unit.toCmolcPerDm3(value);
    }

    private static void requirePresentAndNotNegative(BigDecimal value, String field) {
        if (value == null) {
            throw new AgroCalculationInputException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Teor obrigatório ausente: " + field);
        }
        requireNotNegativeWhenPresent(value, field);
    }

    private static void requireNotNegativeWhenPresent(BigDecimal value, String field) {
        if (value != null && value.signum() < 0) {
            throw new AgroCalculationInputException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "Teor negativo não é válido em análise de solo: " + field);
        }
    }
}
