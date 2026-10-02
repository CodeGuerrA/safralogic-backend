package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropHistoryEntry;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;

/**
 * Adubação de soja e milho (INT-03). Oráculo: as tabelas e os exemplos dos manuais, lidos na
 * página — o principal é o exemplo do N do milho do livro do Cerrado (p. 143): 80 kg/ha.
 */
class FertilizationRecommenderTest {

    private final FertilizationRecommender recommender = new FertilizationRecommender();

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** Classe de P e de K pela posição na escala do manual (1 = a mais baixa). */
    private static SoilInterpretation classes(Integer phosphorus, Integer potassium) {
        return new SoilInterpretation(SoilRegion.UNDEFINED, "manual", List.of(
                classOf(InterpretedAttribute.PHOSPHORUS, phosphorus), classOf(InterpretedAttribute.POTASSIUM, potassium)));
    }

    private static AttributeInterpretation classOf(InterpretedAttribute attribute, Integer position) {
        return position == null
                ? AttributeInterpretation.notAvailable(attribute, null, InterpretationUnit.MG_DM3, "Sem extrator.")
                : new AttributeInterpretation(attribute, InterpretationStatus.AVAILABLE, d("10"),
                        InterpretationUnit.MG_DM3, "classe", position, List.of("a", "b", "c", "d", "e"), "fonte",
                        List.of(), null);
    }

    private FertilizationRecommendation recommend(SoilRegion region, FieldCrop crop, String yield, Integer p, Integer k,
            String clay, String cec, String organicMatter, CroppingOrder order, PreviousCrop previous,
            List<CropHistoryEntry> history) {
        return recommender.recommend(new FertilizationRequest(region, crop, d(yield), classes(p, k),
                clay == null ? null : d(clay), cec == null ? null : d(cec),
                organicMatter == null ? null : d(organicMatter), order, previous, history));
    }

    private static List<NutrientDose> doses(FertilizationRecommendation result, Nutrient nutrient) {
        return result.doses().stream().filter(dose -> dose.nutrient() == nutrient).toList();
    }

    private static BigDecimal single(FertilizationRecommendation result, Nutrient nutrient) {
        List<NutrientDose> found = doses(result, nutrient);
        assertThat(found).hasSize(1);
        return found.get(0).minimum();
    }

    @Test
    void cerradoCornNitrogenMatchesTheBookExample() {
        // p. 143: 10 t/ha, MO 3 %, soja 60 sc há 3 anos, milho 140 sc há 2, soja 65 sc na última → 79,8 ≈ 80.
        FertilizationRecommendation result = recommend(SoilRegion.CERRADO, FieldCrop.CORN, "10", 4, 3, "42", "8", "3",
                null, null, List.of(new CropHistoryEntry(PreviousCrop.LEGUME, d("60"), 3),
                        new CropHistoryEntry(PreviousCrop.GRASS, d("140"), 2),
                        new CropHistoryEntry(PreviousCrop.LEGUME, d("65"), 1)));

        assertThat(single(result, Nutrient.N)).isEqualByComparingTo("80");
    }

    @Test
    void cerradoSoybeanLowPhosphorusGetsCorrectionAndMaintenance() {
        // P baixo (2), argila 42 %: Tabela 8 sequeiro dá 100; manutenção 3 t x 20 = 60. K médio, CTC 8,7: 50 + 60.
        FertilizationRecommendation result = recommend(SoilRegion.CERRADO, FieldCrop.SOYBEAN, "3", 2, 2, "42", "8.7",
                "2.4", null, null, List.of());

        assertThat(doses(result, Nutrient.P2O5)).extracting(NutrientDose::minimum)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(d("100"), d("60"));
        assertThat(doses(result, Nutrient.K2O)).extracting(NutrientDose::minimum)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(d("50"), d("60"));
        assertThat(result.assumptions()).anyMatch(text -> text.contains("sequeiro"));
    }

    @Test
    void southSoybeanByClassCroppingAndExtraTons() {
        // 6.1.18, 1º cultivo, P baixo (95) e K baixo (115); 4 t/ha: +15 de P e +25 de K por tonelada acima de 3.
        FertilizationRecommendation result = recommend(SoilRegion.SOUTH, FieldCrop.SOYBEAN, "4", 2, 2, null, null,
                null, CroppingOrder.FIRST, null, List.of());

        assertThat(single(result, Nutrient.P2O5)).isEqualByComparingTo("110");
        assertThat(single(result, Nutrient.K2O)).isEqualByComparingTo("140");
    }

    @Test
    void southVeryHighSoilGetsNothingInTheFirstCroppingAndUpToMaintenanceInTheSecond() {
        FertilizationRecommendation first = recommend(SoilRegion.SOUTH, FieldCrop.SOYBEAN, "3", 5, 5, null, null, null,
                CroppingOrder.FIRST, null, List.of());
        FertilizationRecommendation second = recommend(SoilRegion.SOUTH, FieldCrop.SOYBEAN, "3", 5, 5, null, null,
                null, CroppingOrder.SECOND, null, List.of());

        assertThat(single(first, Nutrient.P2O5)).isEqualByComparingTo("0");
        NutrientDose upTo = doses(second, Nutrient.P2O5).get(0);
        assertThat(upTo.minimum()).isEqualByComparingTo("0");
        assertThat(upTo.maximum()).isEqualByComparingTo("45");
    }

    @Test
    void southCornNitrogenByOrganicMatterAndPreviousCrop() {
        // 6.1.14: MO 2 % e gramínea antecedente = 90; 8 t/ha: +15 por tonelada acima de 6 = 120.
        FertilizationRecommendation result = recommend(SoilRegion.SOUTH, FieldCrop.CORN, "8", 3, 3, null, null, "2",
                CroppingOrder.FIRST, PreviousCrop.GRASS, List.of());

        assertThat(single(result, Nutrient.N)).isEqualByComparingTo("120");
        assertThat(single(result, Nutrient.P2O5)).isEqualByComparingTo("160"); // 130 + 2 x 15
    }

    @Test
    void southCornNitrogenNeedsThePreviousCrop() {
        FertilizationRecommendation result = recommend(SoilRegion.SOUTH, FieldCrop.CORN, "6", 3, 3, null, null, "2",
                null, null, List.of());

        NutrientDose n = doses(result, Nutrient.N).get(0);
        assertThat(n.minimum()).isNull();
        assertThat(n.reason()).contains("antecedente");
    }

    @Test
    void minasGeraisCornByYieldBandAndRotationWithSoybean() {
        // 18.4.13.1, 6-8 t/ha: P médio 80, K bom 40, N de cobertura 100 − 20 (após soja) = 80.
        FertilizationRecommendation result = recommend(SoilRegion.MINAS_GERAIS, FieldCrop.CORN, "7", 3, 4, null, null,
                null, null, PreviousCrop.LEGUME, List.of());

        assertThat(single(result, Nutrient.P2O5)).isEqualByComparingTo("80");
        assertThat(single(result, Nutrient.K2O)).isEqualByComparingTo("40");
        assertThat(doses(result, Nutrient.N)).filteredOn(dose -> dose.stage().equals("Cobertura"))
                .singleElement().extracting(NutrientDose::minimum).satisfies(value ->
                        assertThat((BigDecimal) value).isEqualByComparingTo("80"));
    }

    @Test
    void minasGeraisVeryLowUsesTheChapter5PrincipleAndVeryGoodHasNoDose() {
        FertilizationRecommendation result = recommend(SoilRegion.MINAS_GERAIS, FieldCrop.SOYBEAN, "3", 1, 5, null,
                null, null, null, null, List.of());

        assertThat(single(result, Nutrient.P2O5)).isEqualByComparingTo("150"); // 1,25 x 120
        assertThat(doses(result, Nutrient.K2O).get(0).reason()).contains("reposição");
    }

    @Test
    void saoPauloSoybeanByYieldBandAndClasses() {
        // 19.12, 3,0-3,4 t/ha: P resina baixo (7-15) 70; K médio (1,6-3,0) 50; S 15 x 3,2 = 48.
        FertilizationRecommendation result = recommend(SoilRegion.SAO_PAULO, FieldCrop.SOYBEAN, "3.2", 2, 3, null,
                null, null, null, null, List.of());

        assertThat(single(result, Nutrient.P2O5)).isEqualByComparingTo("70");
        assertThat(single(result, Nutrient.K2O)).isEqualByComparingTo("50");
        assertThat(single(result, Nutrient.S)).isEqualByComparingTo("48");
    }

    @Test
    void saoPauloCornPhosphorusAndPotassiumButNoNitrogen() {
        // 13.7, 6-8 t/ha: P muito baixo 90; K alto (> 3,0) 30 no plantio e nada em cobertura. N fora (cópias divergem).
        FertilizationRecommendation result = recommend(SoilRegion.SAO_PAULO, FieldCrop.CORN, "7", 1, 4, null, null,
                null, null, null, List.of());

        assertThat(single(result, Nutrient.P2O5)).isEqualByComparingTo("90");
        assertThat(doses(result, Nutrient.K2O)).extracting(NutrientDose::minimum)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(d("30"), d("0"));
        assertThat(doses(result, Nutrient.N).get(0).reason()).contains("divergem");
    }

    @Test
    void phosphorusWithoutClassSaysWhy() {
        FertilizationRecommendation result = recommend(SoilRegion.SOUTH, FieldCrop.SOYBEAN, "3", null, 2, null, null,
                null, CroppingOrder.FIRST, null, List.of());

        assertThat(doses(result, Nutrient.P2O5).get(0).reason()).contains("Sem classe de P").contains("Sem extrator");
    }

    @Test
    void onlySoybeanAndCorn() {
        FertilizationRecommendation result = recommend(SoilRegion.CERRADO, FieldCrop.COFFEE, "3", 2, 2, null, null,
                null, null, null, List.of());

        assertThat(result.doses()).singleElement().extracting(NutrientDose::reason).asString()
                .contains("soja e milho");
    }
}
