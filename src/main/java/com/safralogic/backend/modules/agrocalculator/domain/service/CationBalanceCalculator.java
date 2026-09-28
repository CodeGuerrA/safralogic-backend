package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceRange;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalanceIndicator;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSampleSteps;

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
    private static final String RATIO_REFERENCE = "ANDA, Boletim Técnico 2 (2004), Tabela 5A";
    private static final String PARTICIPATION_REFERENCE =
            "ANDA, Boletim Técnico 2 (2004), balanço teórico ideal";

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
                steps(sample, calcium, magnesium, potassium, totalCec),
                AgronomicMethod.CATION_BALANCE);
    }

    /**
     * Fita do balanço: SB e T (mesmos passos dos índices), as quatro relações da
     * Tabela 5A e as participações do balanço teórico ideal (ANDA, Boletim Técnico
     * 2, 2004). Relação com divisor zero entra explicada, sem valor.
     */
    private static List<CalculationStep> steps(SoilSample sample, BigDecimal calcium, BigDecimal magnesium,
            BigDecimal potassium, BigDecimal totalCec) {
        List<CalculationStep> steps = new ArrayList<>(SoilSampleSteps.conversion(sample));
        steps.add(SoilSampleSteps.sumOfBases(sample));
        steps.add(SoilSampleSteps.totalCec(sample));
        steps.add(ratioStep("Ca/Mg", operand(calcium), calcium, magnesium, "Mg"));
        steps.add(ratioStep("Ca/K", operand(calcium), calcium, potassium, "K"));
        steps.add(ratioStep("Mg/K", operand(magnesium), magnesium, potassium, "K"));
        steps.add(ratioStep("(Ca+Mg)/K", "(" + operand(calcium) + " + " + operand(magnesium) + ")",
                calcium.add(magnesium), potassium, "K"));
        steps.add(participationStep("Ca", calcium, totalCec));
        steps.add(participationStep("Mg", magnesium, totalCec));
        steps.add(participationStep("K", potassium, totalCec));
        return List.copyOf(steps);
    }

    private static CalculationStep ratioStep(String ratio, String numeratorText, BigDecimal numerator,
            BigDecimal divisor, String divisorSymbol) {
        String label = "Relação " + ratio;
        if (divisor.signum() == 0) {
            return new CalculationStep(label, ratio, divisorSymbol + " = 0: relação " + ratio + " indefinida",
                    null, null, RATIO_REFERENCE);
        }
        BigDecimal exact = numerator.divide(divisor, PRECISION);
        return new CalculationStep(label, ratio,
                numeratorText + " / " + operand(divisor) + " = " + rounded(exact, SCALE),
                round(exact), null, RATIO_REFERENCE);
    }

    private static CalculationStep participationStep(String cation, BigDecimal value, BigDecimal totalCec) {
        BigDecimal exact = value.multiply(ONE_HUNDRED).divide(totalCec, PRECISION);
        return new CalculationStep("Participação do " + cation + " na CTC", cation + "% = 100 × " + cation + " / T",
                "100 × " + operand(value) + " / " + operand(totalCec) + " = " + rounded(exact, SCALE),
                round(exact), "%", PARTICIPATION_REFERENCE);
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
