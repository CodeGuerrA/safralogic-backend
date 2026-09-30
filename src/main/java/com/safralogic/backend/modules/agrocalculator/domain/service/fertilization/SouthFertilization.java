package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import static com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.Doses.kg;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;

/**
 * RS e SC: Manual de Calagem e Adubação RS/SC (CQFS-RS/SC, 2016), 6.1.18 (soja) e 6.1.14 (milho).
 * P e K por classe (muito baixo a muito alto) e por cultivo depois da análise — a correção
 * gradual da Tabela 6.1.4 já está dentro das tabelas —, mais o acréscimo por tonelada acima do
 * rendimento de referência. N do milho pela MO e pela cultura antecedente.
 */
public class SouthFertilization implements RegionalFertilization {

    private static final String BOOK = "Manual de Calagem e Adubação RS/SC (CQFS-RS/SC, 2016), ";
    private static final String SOY = BOOK + "6.1.18 Soja";
    private static final String CORN = BOOK + "6.1.14 Milho";
    private static final String SOWING = "Semeadura";
    /** [classe 1 a 5][1º, 2º cultivo], kg/ha; na classe muito alto, 2º cultivo é "até". */
    private static final int[][] SOY_P = { { 155, 95 }, { 95, 75 }, { 85, 45 }, { 45, 45 }, { 0, 45 } };
    private static final int[][] SOY_K = { { 155, 115 }, { 115, 95 }, { 105, 75 }, { 75, 75 }, { 0, 75 } };
    private static final int[][] CORN_P = { { 200, 140 }, { 140, 120 }, { 130, 90 }, { 90, 90 }, { 0, 90 } };
    private static final int[][] CORN_K = { { 140, 100 }, { 100, 80 }, { 90, 60 }, { 60, 60 }, { 0, 60 } };
    /** N do milho [MO até 2,5 / 2,6 a 5,0 / acima de 5,0 %][leguminosa, consorciação ou pousio, gramínea]. */
    private static final int[][] CORN_N = { { 70, 80, 90 }, { 50, 60, 70 }, { 40, 40, 50 } };
    private static final int VERY_HIGH = 5;

    @Override
    public List<NutrientDose> soybean(FertilizationContext context, List<String> assumptions) {
        int order = order(context, assumptions);
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(NutrientDose.of(Nutrient.N, SOWING, kg(0), SOY,
                "Não se recomenda N: a inoculação supre pela fixação biológica."));
        doses.add(byClass(Nutrient.P2O5, context.phosphorusClass(), context.phosphorusMissing(), SOY_P, order,
                Doses.tonsAbove(context.expectedYield(), "3").multiply(kg(15)), SOY));
        doses.add(byClass(Nutrient.K2O, context.potassiumClass(), context.potassiumMissing(), SOY_K, order,
                Doses.tonsAbove(context.expectedYield(), "3").multiply(kg(25)), SOY));
        return doses;
    }

    @Override
    public List<NutrientDose> corn(FertilizationContext context, List<String> assumptions) {
        int order = order(context, assumptions);
        BigDecimal tonsAbove = Doses.tonsAbove(context.expectedYield(), "6");
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(cornNitrogen(context, tonsAbove));
        doses.add(byClass(Nutrient.P2O5, context.phosphorusClass(), context.phosphorusMissing(), CORN_P, order,
                tonsAbove.multiply(kg(15)), CORN));
        doses.add(byClass(Nutrient.K2O, context.potassiumClass(), context.potassiumMissing(), CORN_K, order,
                tonsAbove.multiply(kg(10)), CORN));
        return doses;
    }

    private static NutrientDose cornNitrogen(FertilizationContext context, BigDecimal tonsAbove) {
        String stage = "Semeadura + cobertura";
        if (context.organicMatterPercent() == null) {
            return NutrientDose.none(Nutrient.N, stage, "O N do milho depende da MO do solo, e o laudo não a traz.");
        }
        if (context.previousCrop() == null) {
            return NutrientDose.none(Nutrient.N, stage,
                    "O N do milho depende da cultura antecedente: informe se foi leguminosa, consorciação ou pousio, "
                            + "ou gramínea.");
        }
        BigDecimal organicMatter = context.organicMatterPercent();
        int row = organicMatter.compareTo(new BigDecimal("2.5")) <= 0 ? 0
                : organicMatter.compareTo(new BigDecimal("5.0")) <= 0 ? 1 : 2;
        int column = switch (context.previousCrop()) {
            case LEGUME -> 0;
            case MIXED_OR_FALLOW -> 1;
            case GRASS -> 2;
        };
        BigDecimal base = kg(CORN_N[row][column]);
        BigDecimal extra = tonsAbove.multiply(kg(15));
        String note = "Tabela do N pela MO (" + Doses.decimal(organicMatter) + " %) e pela cultura antecedente; "
                + "acima de 6 t/ha, +15 kg de N por tonelada. No plantio direto, 20 a 40 kg na semeadura "
                + "sobre gramínea e 10 a 20 sobre leguminosa; o resto em cobertura (V4 a V6).";
        return row == 2
                ? NutrientDose.range(Nutrient.N, stage, kg(0), base.add(extra), CORN, "Até o valor: MO acima de 5 %. "
                        + note)
                : NutrientDose.of(Nutrient.N, stage, base.add(extra), CORN, note);
    }

    /** Muito alto: 0 no 1º cultivo e "até a manutenção" no 2º; nas demais, a tabela mais o acréscimo. */
    private static NutrientDose byClass(Nutrient nutrient, Integer position, String missing, int[][] table, int order,
            BigDecimal extra, String source) {
        if (position == null) {
            return NutrientDose.none(nutrient, SOWING, missing);
        }
        BigDecimal base = kg(table[position - 1][order]);
        if (position == VERY_HIGH) {
            return order == 0
                    ? NutrientDose.of(nutrient, SOWING, kg(0), source, "Teor muito alto: não aplicar no 1º cultivo.")
                    : NutrientDose.range(nutrient, SOWING, kg(0), base, source,
                            "Teor muito alto: de nada até a manutenção, a critério do técnico (Tabela 6.1.4).");
        }
        String note = extra.signum() > 0
                ? "Inclui o acréscimo por tonelada acima do rendimento de referência (+" + Doses.decimal(extra) + " kg/ha)."
                : null;
        return NutrientDose.of(nutrient, SOWING, base.add(extra), source, note);
    }

    private static int order(FertilizationContext context, List<String> assumptions) {
        if (context.croppingOrder() == null) {
            assumptions.add("Considera o 1º cultivo depois da análise de solo; no 2º as doses de P e K mudam "
                    + "(Tabela 6.1.4).");
            return 0;
        }
        return context.croppingOrder() == CroppingOrder.FIRST ? 0 : 1;
    }
}
