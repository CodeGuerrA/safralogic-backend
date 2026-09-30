package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import static com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.Doses.kg;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropHistoryEntry;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;

/**
 * Cerrado: Sousa & Lobato (eds.), Cerrado: correção do solo e adubação, 2ª ed. (Embrapa, 2004).
 * P: corretiva total pela Tabela 8 (sequeiro) nas classes muito baixa a média, e manutenção
 * proporcional ao exemplo do livro (60 kg de P₂O₅ para 3 t de soja; 90 kg para 9 t de milho,
 * p. 160); Tabela 11 no teor alto. K: corretiva total pela Tabela 5 e manutenção pelos exemplos
 * da p. 181 (60 kg de K₂O para 3 t de soja; 48 kg para 8 t de milho); 50 % da manutenção no
 * teor alto. N do milho: Dose = (RNC − SNS) × 1,33 (p. 142).
 */
public class CerradoFertilization implements RegionalFertilization {

    private static final String BOOK = "Sousa & Lobato (2004), Cerrado: correção do solo e adubação, ";
    private static final String PHOSPHORUS = BOOK + "cap. Adubação com fósforo";
    private static final String POTASSIUM = BOOK + "cap. Adubação potássica, Tabela 5";
    private static final String NITROGEN = BOOK + "cap. Adubação com nitrogênio";
    private static final String RAINFED = "Considera sistema de sequeiro: a Tabela 8 tem outra coluna para o "
            + "irrigado, e o talhão não diz se é irrigado.";
    /** Tabela 8, sequeiro [argila até 15, 16-35, 36-60, acima de 60 %][muito baixa, baixa, média]. */
    private static final int[][] CORRECTIVE_PHOSPHORUS = { { 60, 30, 15 }, { 100, 50, 25 }, { 200, 100, 50 },
            { 280, 140, 70 } };
    private static final int P_HIGH = 5;
    /** Tabela 5, corretiva total [CTC menor que 4, CTC igual ou maior que 4][baixo, médio]. */
    private static final int[][] CORRECTIVE_POTASSIUM = { { 50, 25 }, { 100, 50 } };
    private static final int K_ADEQUATE = 3;
    private static final int K_HIGH = 4;
    private static final BigDecimal NITROGEN_EFFICIENCY = new BigDecimal("1.33");

    @Override
    public List<NutrientDose> soybean(FertilizationContext context, List<String> assumptions) {
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(NutrientDose.of(Nutrient.N, "Semeadura", kg(0), NITROGEN,
                "Soja: N pela inoculação (fixação biológica), sem adubo nitrogenado."));
        doses.addAll(phosphorus(context, assumptions, kg(20), "60 kg de P₂O₅ para 3 t/ha de soja"));
        doses.addAll(potassium(context, kg(20), "60 kg de K₂O para 3 t/ha de soja"));
        return doses;
    }

    @Override
    public List<NutrientDose> corn(FertilizationContext context, List<String> assumptions) {
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(nitrogen(context, assumptions));
        doses.addAll(phosphorus(context, assumptions, kg(10), "90 kg de P₂O₅ para 9 t/ha de milho"));
        doses.addAll(potassium(context, kg(6), "48 kg de K₂O para 8 t/ha de milho"));
        return doses;
    }

    private static List<NutrientDose> phosphorus(FertilizationContext context, List<String> assumptions,
            BigDecimal perTon, String example) {
        Integer position = context.phosphorusClass();
        if (position == null) {
            return List.of(NutrientDose.none(Nutrient.P2O5, "Manutenção (sulco)", context.phosphorusMissing()));
        }
        if (position == P_HIGH) {
            return List.of(NutrientDose.range(Nutrient.P2O5, "Manutenção (sulco)", kg(30), kg(50),
                    PHOSPHORUS + ", Tabela 11",
                    "Teor alto: 30 a 50 kg/ha no sequeiro; com limitação financeira, pode-se deixar de adubar por um tempo."));
        }
        List<NutrientDose> doses = new ArrayList<>();
        if (position <= 3) {
            assumptions.add(RAINFED);
            BigDecimal clay = context.clayPercent();
            doses.add(clay == null
                    ? NutrientDose.none(Nutrient.P2O5, "Corretiva (a lanço, incorporada)",
                            "A corretiva da Tabela 8 depende da argila, e o laudo não a traz.")
                    : NutrientDose.of(Nutrient.P2O5, "Corretiva (a lanço, incorporada)",
                            kg(CORRECTIVE_PHOSPHORUS[clayRow(clay)][position - 1]), PHOSPHORUS + ", Tabela 8",
                            "Correção total; a Tabela 10 dá a opção gradual em 5 anos."));
        }
        doses.add(NutrientDose.of(Nutrient.P2O5, "Manutenção (sulco)", context.expectedYield().multiply(perTon),
                PHOSPHORUS + ", Tabela 11", "Proporcional ao exemplo do livro (" + example + ", p. 160)."));
        return doses;
    }

    private static List<NutrientDose> potassium(FertilizationContext context, BigDecimal perTon, String example) {
        Integer position = context.potassiumClass();
        if (position == null) {
            return List.of(NutrientDose.none(Nutrient.K2O, "Manutenção", context.potassiumMissing()));
        }
        BigDecimal maintenance = context.expectedYield().multiply(perTon);
        String note = "Proporcional ao exemplo do livro (" + example + ", p. 181); acima de 100 kg/ha, parcelar "
                + "ou aplicar a lanço.";
        if (position == K_HIGH) {
            return List.of(NutrientDose.of(Nutrient.K2O, "Manutenção", maintenance.divide(BigDecimal.TWO), POTASSIUM,
                    "Teor alto: 50 % da manutenção (nota 2 da Tabela 5). " + note));
        }
        List<NutrientDose> doses = new ArrayList<>();
        if (position < K_ADEQUATE) {
            doses.add(context.totalCec() == null
                    ? NutrientDose.none(Nutrient.K2O, "Corretiva (a lanço)",
                            "A corretiva da Tabela 5 depende da CTC a pH 7, e falta teor para calculá-la.")
                    : NutrientDose.of(Nutrient.K2O, "Corretiva (a lanço)",
                            kg(CORRECTIVE_POTASSIUM[context.totalCec().compareTo(new BigDecimal("4")) < 0 ? 0 : 1]
                                    [position - 1]),
                            POTASSIUM, "Correção total; a Tabela 5 dá a opção gradual."));
        }
        doses.add(NutrientDose.of(Nutrient.K2O, "Manutenção", maintenance, POTASSIUM, note));
        return doses;
    }

    /**
     * Dose = (RNC − SNS) × 1,33: RNC = 20 kg de N por tonelada de milho; SNS = 30 kg por 1 % de
     * MO mais o histórico (sacos × 0,45, 0,22 ou 0,11 para leguminosa há 1, 2 ou 3 anos; × 0,1
     * para gramínea). Arredondada como o exemplo do livro (79,8 → 80).
     */
    private static NutrientDose nitrogen(FertilizationContext context, List<String> assumptions) {
        String stage = "1/5 a 1/3 no plantio, o resto em cobertura";
        if (context.organicMatterPercent() == null) {
            return NutrientDose.none(Nutrient.N, stage, "O N do milho sai da MO do solo, e o laudo não a traz.");
        }
        BigDecimal required = context.expectedYield().multiply(kg(20));
        BigDecimal supplied = context.organicMatterPercent().multiply(kg(30));
        if (context.cropHistory().isEmpty()) {
            assumptions.add("Sem o histórico dos 3 últimos cultivos, o N suprido pelo solo sai só da MO; o livro soma "
                    + "a contribuição das culturas anteriores.");
        }
        for (CropHistoryEntry entry : context.cropHistory()) {
            if (entry.type() == PreviousCrop.MIXED_OR_FALLOW) {
                assumptions.add("Consorciação ou pousio no histórico não soma N: o livro só dá coeficiente para "
                        + "leguminosa e gramínea.");
                continue;
            }
            supplied = supplied.add(entry.sacksPerHectare().multiply(historyFactor(entry)));
        }
        BigDecimal dose = required.subtract(supplied).multiply(NITROGEN_EFFICIENCY).max(BigDecimal.ZERO)
                .setScale(0, RoundingMode.HALF_UP);
        return NutrientDose.of(Nutrient.N, stage, dose, NITROGEN + ", p. 142-143",
                "RNC " + Doses.decimal(required) + " − SNS " + Doses.decimal(supplied) + ", × 1,33 (eficiência de 75 %).");
    }

    private static BigDecimal historyFactor(CropHistoryEntry entry) {
        if (entry.type() == PreviousCrop.LEGUME) {
            return switch (entry.yearsAgo()) {
                case 1 -> new BigDecimal("0.45");
                case 2 -> new BigDecimal("0.22");
                default -> new BigDecimal("0.11");
            };
        }
        // Gramínea: 0,1 em qualquer dos 3 anos.
        return new BigDecimal("0.1");
    }

    private static int clayRow(BigDecimal clay) {
        if (clay.compareTo(new BigDecimal("15")) <= 0) {
            return 0;
        }
        if (clay.compareTo(new BigDecimal("35")) <= 0) {
            return 1;
        }
        return clay.compareTo(new BigDecimal("60")) <= 0 ? 2 : 3;
    }
}
