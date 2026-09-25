package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceRange;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalanceIndicator;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Relações entre bases e participação de cada cátion na CTC a pH 7,0, conforme
 * LOPES & GUILHERME (Boletim Técnico 2, ANDA, ed. rev. 2004).
 *
 * Mesma regra de arredondamento dos índices do complexo sortivo (ABNT NBR
 * 5891, via AgronomicRounding): uma casa na
 * saída, e a classe é derivada do valor já arredondado para que número e
 * interpretação nunca divirjam. Divisor zero não é erro: Mg ou K iguais a zero
 * são uma leitura legítima do laudo, e a relação simplesmente não existe.
 */
public class CationBalanceCalculator {

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int SCALE = 1;

    private static final String REASON_ZERO_MAGNESIUM =
            "Magnésio igual a zero na amostra: relação %s indefinida.";
    private static final String REASON_ZERO_POTASSIUM =
            "Potássio igual a zero na amostra: relação %s indefinida.";

    public CationBalance calculate(SoilSample sample) {
        BigDecimal calcium = sample.unit().toCmolcPerDm3(sample.calcium());
        BigDecimal magnesium = sample.unit().toCmolcPerDm3(sample.magnesium());
        BigDecimal potassium = sample.unit().toCmolcPerDm3(sample.potassium());
        BigDecimal totalCec = requireNonZeroTotalCec(sample);

        return new CationBalance(
                ratio(calcium, magnesium, CationBalanceRange.CALCIUM_MAGNESIUM_RATIO,
                        REASON_ZERO_MAGNESIUM.formatted("Ca/Mg")),
                ratio(calcium, potassium, CationBalanceRange.CALCIUM_POTASSIUM_RATIO,
                        REASON_ZERO_POTASSIUM.formatted("Ca/K")),
                ratio(magnesium, potassium, CationBalanceRange.MAGNESIUM_POTASSIUM_RATIO,
                        REASON_ZERO_POTASSIUM.formatted("Mg/K")),
                ratio(calcium.add(magnesium), potassium,
                        CationBalanceRange.CALCIUM_PLUS_MAGNESIUM_POTASSIUM_RATIO,
                        REASON_ZERO_POTASSIUM.formatted("(Ca+Mg)/K")),
                saturation(calcium, totalCec, CationBalanceRange.CALCIUM_SATURATION),
                saturation(magnesium, totalCec, CationBalanceRange.MAGNESIUM_SATURATION),
                saturation(potassium, totalCec, CationBalanceRange.POTASSIUM_SATURATION),
                AgronomicMethod.CATION_BALANCE);
    }

    private static CationBalanceIndicator ratio(BigDecimal numerator, BigDecimal divisor,
            CationBalanceRange range, String zeroDivisorReason) {
        if (divisor.signum() == 0) {
            return CationBalanceIndicator.undefined(range, zeroDivisorReason);
        }
        return CationBalanceIndicator.of(round(numerator.divide(divisor, PRECISION)), range);
    }

    private static CationBalanceIndicator saturation(BigDecimal cation, BigDecimal totalCec,
            CationBalanceRange range) {
        return CationBalanceIndicator.of(
                round(cation.multiply(ONE_HUNDRED).divide(totalCec, PRECISION)), range);
    }

    /** T = 0 é amostra sem nenhum teor: mesma falha que os índices do complexo sortivo. */
    private static BigDecimal requireNonZeroTotalCec(SoilSample sample) {
        BigDecimal totalCec = sample.totalCec();
        if (totalCec.signum() == 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_ZERO_TOTAL_CEC,
                    "CTC total igual a zero: participação dos cátions indefinida");
        }
        return totalCec;
    }

    private static BigDecimal round(BigDecimal value) {
        return AgronomicRounding.round(value, SCALE);
    }
}
