package com.safralogic.backend.modules.agrocalculator.domain.model;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;

/**
 * Passos da fita que derivam da amostra — soma de bases, CTC, saturações —,
 * escritos uma vez para os índices e para a calagem. Cada passo cita o item do
 * Manual de Métodos de Análise de Solo (Embrapa, 3. ed., 2017) de onde vem a
 * fórmula; a PST, o Doc. 206 (Embrapa Tabuleiros Costeiros, 2015).
 *
 * Os valores são os da própria SoilSample, em cmolc/dm3; laudo em mmolc/dm3
 * ganha antes um passo de conversão, para os números da fita não parecerem
 * outros que os digitados.
 */
public final class SoilSampleSteps {

    private static final int CATION_SCALE = 2;
    private static final int PERCENTAGE_SCALE = 1;
    private static final String CMOLC = "cmolc/dm³";

    private SoilSampleSteps() {
    }

    /** Conversão mmolc → cmolc (÷ 10); vazia quando o laudo já está em cmolc/dm3. */
    public static List<CalculationStep> conversion(SoilSample sample) {
        if (sample.unit() == CationUnit.CMOLC_DM3) {
            return List.of();
        }
        StringJoiner converted = new StringJoiner("; ");
        converted.add(converted("Ca", sample.calcium(), sample));
        converted.add(converted("Mg", sample.magnesium(), sample));
        converted.add(converted("K", sample.potassium(), sample));
        if (sample.sodium() != null) {
            converted.add(converted("Na", sample.sodium(), sample));
        }
        if (sample.aluminum() != null) {
            converted.add(converted("Al", sample.aluminum(), sample));
        }
        converted.add(converted("H+Al", sample.potentialAcidity(), sample));
        return List.of(new CalculationStep("Teores em cmolc/dm³", "cmolc/dm³ = mmolc/dm³ ÷ 10",
                converted.toString(), null, CMOLC, null));
    }

    public static CalculationStep sumOfBases(SoilSample sample) {
        CationUnit unit = sample.unit();
        List<BigDecimal> bases = new ArrayList<>(List.of(unit.toCmolcPerDm3(sample.calcium()),
                unit.toCmolcPerDm3(sample.magnesium()), unit.toCmolcPerDm3(sample.potassium())));
        String formula = "SB = Ca + Mg + K";
        if (sample.sodium() != null) {
            bases.add(unit.toCmolcPerDm3(sample.sodium()));
            formula += " + Na";
        }
        StringJoiner sum = new StringJoiner(" + ");
        bases.forEach(base -> sum.add(operand(base)));
        return new CalculationStep("Soma de bases (SB)", formula,
                sum + " = " + rounded(sample.sumOfBases(), CATION_SCALE),
                AgronomicRounding.round(sample.sumOfBases(), CATION_SCALE), CMOLC, "Embrapa (2017), item 6.2");
    }

    /** Sem Al trocável no laudo não há CTC efetiva: lista vazia. */
    public static List<CalculationStep> effectiveCec(SoilSample sample) {
        if (sample.aluminum() == null) {
            return List.of();
        }
        return List.of(new CalculationStep("CTC efetiva (t)", "t = SB + Al",
                operand(sample.sumOfBases()) + " + " + operand(sample.unit().toCmolcPerDm3(sample.aluminum()))
                        + " = " + rounded(sample.effectiveCec(), CATION_SCALE),
                AgronomicRounding.round(sample.effectiveCec(), CATION_SCALE), CMOLC, "Embrapa (2017), item 6.3"));
    }

    public static CalculationStep totalCec(SoilSample sample) {
        return new CalculationStep("CTC a pH 7,0 (T)", "T = SB + (H+Al)",
                operand(sample.sumOfBases()) + " + " + operand(sample.potentialAcidityInCmolc()) + " = "
                        + rounded(sample.totalCec(), CATION_SCALE),
                AgronomicRounding.round(sample.totalCec(), CATION_SCALE), CMOLC, "Embrapa (2017), item 6.4");
    }

    /**
     * V% com rótulo e símbolo de quem usa: nos índices é a saturação da amostra
     * (V%); na calagem, a atual (V1), contra a desejada (V2).
     */
    public static CalculationStep baseSaturation(SoilSample sample, String label, String symbol) {
        return new CalculationStep(label, symbol + " = 100 × SB / T",
                "100 × " + operand(sample.sumOfBases()) + " / " + operand(sample.totalCec()) + " = "
                        + rounded(sample.baseSaturation(), PERCENTAGE_SCALE),
                AgronomicRounding.round(sample.baseSaturation(), PERCENTAGE_SCALE), "%", "Embrapa (2017), item 6.5");
    }

    /** m% = 100 × Al / t; vazia sem Al trocável no laudo. */
    public static List<CalculationStep> aluminumSaturation(SoilSample sample) {
        BigDecimal saturation = sample.aluminumSaturation();
        if (saturation == null) {
            return List.of();
        }
        return List.of(new CalculationStep("Saturação por alumínio (m%)", "m% = 100 × Al / t",
                "100 × " + operand(sample.unit().toCmolcPerDm3(sample.aluminum())) + " / "
                        + operand(sample.effectiveCec()) + " = " + rounded(saturation, PERCENTAGE_SCALE),
                AgronomicRounding.round(saturation, PERCENTAGE_SCALE), "%", "Embrapa (2017), item 7.2"));
    }

    /** PST = 100 × Na / T; vazia sem sódio no laudo. */
    public static List<CalculationStep> sodiumSaturation(SoilSample sample) {
        BigDecimal saturation = sample.sodiumSaturation();
        if (saturation == null) {
            return List.of();
        }
        return List.of(new CalculationStep("Saturação por sódio (PST)", "PST = 100 × Na / T",
                "100 × " + operand(sample.unit().toCmolcPerDm3(sample.sodium())) + " / "
                        + operand(sample.totalCec()) + " = " + rounded(saturation, PERCENTAGE_SCALE),
                AgronomicRounding.round(saturation, PERCENTAGE_SCALE), "%", "Doc. 206 (Embrapa, 2015)"));
    }

    private static String converted(String symbol, BigDecimal value, SoilSample sample) {
        return symbol + " " + operand(value) + " → " + operand(sample.unit().toCmolcPerDm3(value));
    }
}
