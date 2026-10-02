package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import static com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.Doses.kg;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;

/**
 * SP: Boletim 100 (IAC), 2ª ed., 1996, 19.12 (soja) e 13.7 (milho grão), por faixa de
 * produtividade e pela classe de P resina e de K (as colunas 0-6, 7-15, 16-40 e > 40 mg/dm³ de P
 * e 0-0,7, 0,8-1,5, 1,6-3,0 e > 3,0 mmolc de K são as classes muito baixa a alta; alta e muito
 * alta caem na última coluna). O N do milho fica de fora: as duas cópias do Boletim que se leem
 * divergem nos números, e o impresso não foi conferido.
 */
public class SaoPauloFertilization implements RegionalFertilization {

    private static final String BOOK = "Boletim 100 (IAC), 2ª ed., 1996, ";
    private static final String SOY = BOOK + "19.12 Soja";
    private static final String CORN = BOOK + "13.7 Milho para grãos";
    /** Soja [1,5-1,9 / 2,0-2,4 / 2,5-2,9 / 3,0-3,4 / 3,5-4,0 t/ha][coluna de P]; -1: produtividade improvável. */
    private static final int[][] SOY_P = { { 50, 40, 30, 20 }, { 60, 50, 40, 20 }, { 80, 60, 40, 20 },
            { 90, 70, 50, 30 }, { -1, 80, 50, 40 } };
    private static final int[][] SOY_K = { { 60, 40, 20, 0 }, { 70, 50, 30, 20 }, { 70, 50, 50, 20 },
            { 80, 60, 50, 30 }, { 80, 60, 60, 40 } };
    /** Milho [2-4 / 4-6 / 6-8 / 8-10 / 10-12 t/ha][coluna]; -1: produtividade improvável com P muito baixo. */
    private static final int[][] CORN_P = { { 60, 40, 30, 20 }, { 80, 60, 40, 30 }, { 90, 70, 50, 30 },
            { -1, 90, 60, 40 }, { -1, 100, 70, 50 } };
    private static final int[][] CORN_K = { { 50, 40, 30, 0 }, { 50, 50, 40, 20 }, { 50, 50, 50, 30 },
            { 50, 50, 50, 40 }, { 50, 50, 50, 50 } };
    /** K em cobertura [faixa][0-0,7 / 0,8-1,5 / 1,6-3,0]; acima de 3,0 a tabela não prevê K. */
    private static final int[][] CORN_K_TOP = { { 0, 0, 0 }, { 20, 0, 0 }, { 60, 20, 0 }, { 90, 60, 20 },
            { 110, 80, 40 } };
    private static final String IMPROBABLE = "É improvável obter essa produtividade com P muito baixo, qualquer que "
            + "seja a dose (nota da tabela).";

    @Override
    public List<NutrientDose> soybean(FertilizationContext context, List<String> assumptions) {
        int band = Doses.band(context.expectedYield(), "1.5", "1.9", "2.4", "2.9", "3.4", "4.0");
        if (band < 0) {
            String reason = "A tabela da soja vai de 1,5 a 4,0 t/ha de produtividade esperada.";
            return List.of(NutrientDose.none(Nutrient.P2O5, "Semeadura", reason),
                    NutrientDose.none(Nutrient.K2O, "Semeadura", reason));
        }
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(NutrientDose.of(Nutrient.N, "Semeadura", kg(0), SOY,
                "Primavera-verão: a inoculação dispensa N. No outono-inverno, 50 kg/ha de N."));
        doses.add(byColumn(Nutrient.P2O5, "Semeadura", context.phosphorusClass(), context.phosphorusMissing(),
                SOY_P[band], SOY, null));
        doses.add(byColumn(Nutrient.K2O, "Semeadura", context.potassiumClass(), context.potassiumMissing(),
                SOY_K[band], SOY, "Acima de 50 kg/ha de K₂O, metade em cobertura, principalmente em solo arenoso."));
        doses.add(NutrientDose.of(Nutrient.S, "Semeadura", context.expectedYield().multiply(kg(15)), SOY,
                "15 kg/ha de S por tonelada de produção esperada."));
        return doses;
    }

    @Override
    public List<NutrientDose> corn(FertilizationContext context, List<String> assumptions) {
        int band = Doses.band(context.expectedYield(), "2", "4", "6", "8", "10", "12");
        if (band < 0) {
            String reason = "A tabela do milho vai de 2 a 12 t/ha de produtividade esperada.";
            return List.of(NutrientDose.none(Nutrient.P2O5, "Plantio", reason),
                    NutrientDose.none(Nutrient.K2O, "Plantio", reason));
        }
        List<NutrientDose> doses = new ArrayList<>();
        doses.add(NutrientDose.none(Nutrient.N, "Plantio + cobertura", "As duas cópias do Boletim 100 que se leem "
                + "divergem nas doses de N do milho; sem o impresso para conferir, a calculadora não recomenda N."));
        doses.add(byColumn(Nutrient.P2O5, "Plantio", context.phosphorusClass(), context.phosphorusMissing(),
                CORN_P[band], CORN, null));
        doses.add(byColumn(Nutrient.K2O, "Plantio", context.potassiumClass(), context.potassiumMissing(), CORN_K[band],
                CORN, "Doses acima de 50 kg/ha de K₂O ficam parceladas, com o resto em cobertura."));
        Integer potassium = context.potassiumClass();
        if (potassium == null) {
            doses.add(NutrientDose.none(Nutrient.K2O, "Cobertura", context.potassiumMissing()));
        } else if (column(potassium) == 3) {
            doses.add(NutrientDose.of(Nutrient.K2O, "Cobertura", kg(0), CORN,
                    "A tabela de cobertura não prevê K acima de 3,0 mmolc/dm³."));
        } else {
            doses.add(NutrientDose.of(Nutrient.K2O, "Cobertura", kg(CORN_K_TOP[band][column(potassium)]), CORN,
                    "Em solo argiloso, o K em cobertura pode não ser eficiente."));
        }
        doses.add(NutrientDose.of(Nutrient.S, "Plantio", kg(band <= 1 ? 20 : 40), CORN,
                "20 kg/ha de S até 6 t/ha de grãos e 40 kg/ha acima."));
        return doses;
    }

    private static NutrientDose byColumn(Nutrient nutrient, String stage, Integer position, String missing,
            int[] row, String source, String note) {
        if (position == null) {
            return NutrientDose.none(nutrient, stage, missing);
        }
        int dose = row[column(position)];
        return dose < 0
                ? NutrientDose.none(nutrient, stage, IMPROBABLE)
                : NutrientDose.of(nutrient, stage, BigDecimal.valueOf(dose), source, note);
    }

    /** Classes 1 a 5 (muito baixa a muito alta) nas 4 colunas da tabela: alta e muito alta na última. */
    private static int column(int position) {
        return Math.min(position, 4) - 1;
    }
}
