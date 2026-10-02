package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import static com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.Doses.kg;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;

/**
 * MG: 5ª Aproximação (CFSEMG, 1999), 18.4.15 (soja, Novais) e 18.4.13.1 (milho grão, Alves et
 * al.). As tabelas dão dose para as classes baixa, média e boa; na muito baixa vale o princípio
 * do cap. 5 (1,25 vez a dose da baixa); na muito boa o manual manda só reposição.
 */
public class MinasGeraisFertilization implements RegionalFertilization {

    private static final String BOOK = "5ª Aproximação (CFSEMG, 1999), ";
    private static final String SOY = BOOK + "18.4.15 Soja";
    private static final String CORN = BOOK + "18.4.13.1 Milho grão";
    private static final String VERY_LOW = "Classe muito baixa: 1,25 vez a dose da baixa, pelo princípio geral do "
            + "cap. 5 (a tabela da cultura vai de baixa a boa).";
    private static final String VERY_GOOD = "Classe muito boa: a tabela da cultura não traz dose; o cap. 5 manda só "
            + "reposição, a critério do técnico.";
    /** [baixa, média, boa], kg/ha. */
    private static final int[] SOY_P = { 120, 80, 40 };
    private static final int[] SOY_K = { 120, 80, 40 };
    /** [produtividade 4-6, 6-8, acima de 8 t/ha][baixa, média, boa]. */
    private static final int[][] CORN_P = { { 80, 60, 30 }, { 100, 80, 50 }, { 120, 100, 70 } };
    private static final int[][] CORN_K = { { 50, 40, 20 }, { 70, 60, 40 }, { 90, 80, 60 } };
    private static final int[] CORN_N_TOP = { 60, 100, 140 };

    @Override
    public List<NutrientDose> soybean(FertilizationContext context, List<String> assumptions) {
        assumptions.add("A tabela da soja é para 2,5 a 3,0 t/ha de produtividade esperada.");
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(NutrientDose.of(Nutrient.N, "Plantio", kg(0), SOY,
                "A adubação nitrogenada deve ser eliminada, desde que se faça uma inoculação adequada."));
        doses.add(byClass(Nutrient.P2O5, context.phosphorusClass(), context.phosphorusMissing(), SOY_P, SOY));
        doses.add(byClass(Nutrient.K2O, context.potassiumClass(), context.potassiumMissing(), SOY_K, SOY));
        return doses;
    }

    @Override
    public List<NutrientDose> corn(FertilizationContext context, List<String> assumptions) {
        int band = cornBand(context.expectedYield());
        if (band < 0) {
            String reason = "A tabela do milho grão começa em 4 t/ha de produtividade esperada.";
            return List.of(NutrientDose.none(Nutrient.N, "Plantio + cobertura", reason),
                    NutrientDose.none(Nutrient.P2O5, "Plantio", reason), NutrientDose.none(Nutrient.K2O, "Plantio", reason));
        }
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(NutrientDose.range(Nutrient.N, "Plantio", kg(10), kg(20), CORN,
                "No plantio direto, aumentar o N de plantio para 30 kg/ha."));
        BigDecimal topDressing = kg(CORN_N_TOP[band]);
        String note = "Com 6 a 8 folhas bem desenvolvidas.";
        if (context.previousCrop() == PreviousCrop.LEGUME) {
            topDressing = topDressing.subtract(kg(20));
            note = "Descontados 20 kg/ha: leguminosa antecedente (o manual cita milho em sucessão ou rotação com "
                    + "soja). " + note;
        }
        doses.add(NutrientDose.of(Nutrient.N, "Cobertura", topDressing, CORN, note));
        doses.add(byClass(Nutrient.P2O5, context.phosphorusClass(), context.phosphorusMissing(), CORN_P[band], CORN));
        doses.add(byClass(Nutrient.K2O, context.potassiumClass(), context.potassiumMissing(), CORN_K[band], CORN));
        return doses;
    }

    /** Classes 1 a 5 do cap. 5: muito baixa, baixa, média, boa, muito boa. */
    private static NutrientDose byClass(Nutrient nutrient, Integer position, String missing, int[] lowMediumGood,
            String source) {
        if (position == null) {
            return NutrientDose.none(nutrient, "Plantio", missing);
        }
        return switch (position) {
            case 1 -> NutrientDose.of(nutrient, "Plantio",
                    kg(lowMediumGood[0]).multiply(new BigDecimal("1.25")), source, VERY_LOW);
            case 5 -> NutrientDose.none(nutrient, "Plantio", VERY_GOOD);
            default -> NutrientDose.of(nutrient, "Plantio", kg(lowMediumGood[position - 2]), source, null);
        };
    }

    /** 4-6, 6-8 e acima de 8 t/ha. */
    private static int cornBand(BigDecimal expectedYield) {
        if (expectedYield.compareTo(kg(4)) < 0) {
            return -1;
        }
        if (expectedYield.compareTo(kg(6)) <= 0) {
            return 0;
        }
        return expectedYield.compareTo(kg(8)) <= 0 ? 1 : 2;
    }
}
