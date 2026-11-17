package com.safralogic.backend.modules.soilanalysis.domain.service;

import com.safralogic.backend.modules.agrocalculator.infrastructure.adapter.SoilSampleCationComplexCalculator;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

/**
 * Oráculo: o exercício resolvido de LOPES & GUILHERME, Interpretação de análise
 * de solo (ANDA, Boletim Técnico 2, ed. rev. 2004) — Ca 0,4 · Mg 0,1 · K 0,05 ·
 * Al 1,5 · H+Al 5,2 cmolc/dm3, com SB 0,55 · T 5,75 · V 9,6% · m 73,2% impressos.
 * É o mesmo exemplo do LayerReconcilerTest: a revisão não tem fórmula própria,
 * só devolve os valores corrigidos à reconferência e às faixas que já existem.
 */
class LayerReviewerTest {

    private final LayerReviewer reviewer = new LayerReviewer(
            new LayerReconciler(new SoilSampleCationComplexCalculator()), new LayerRangeChecker(new CationConcentrationConverter()));

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** Os índices impressos ficam guardados na conferência de cada camada. */
    private static List<IndexCheck> printed() {
        return List.of(
                new IndexCheck(ReconciledIndex.SUM_OF_BASES, null, d("0.55"), null, ConsistencyStatus.OK),
                new IndexCheck(ReconciledIndex.TOTAL_CEC, null, d("5.75"), null, ConsistencyStatus.OK),
                new IndexCheck(ReconciledIndex.BASE_SATURATION, null, d("9.6"), null, ConsistencyStatus.OK),
                new IndexCheck(ReconciledIndex.ALUMINUM_SATURATION, null, d("73.2"), null,
                        ConsistencyStatus.OK));
    }

    /** A camada como a leitura gravou, com o Al lido 15 (vírgula perdida). */
    private static SoilAnalysisLayer readWithLostComma() {
        return SoilAnalysisLayer.builder()
                .id(10L)
                .soilAnalysisId(1L)
                .rowIndex(0)
                .calcium(d("0.4"))
                .magnesium(d("0.1"))
                .potassium(d("0.05"))
                .aluminum(d("15"))
                .potentialAcidity(d("5.2"))
                .consistencyStatus(ConsistencyStatus.DIVERGENT)
                .indexChecks(printed())
                .outOfRangeValues(List.of())
                .build();
    }

    private static Map<EditableLayerField, BigDecimal> edit(EditableLayerField field, BigDecimal value) {
        Map<EditableLayerField, BigDecimal> edits = new EnumMap<>(EditableLayerField.class);
        edits.put(field, value);
        return edits;
    }

    private static IndexCheck check(SoilAnalysisLayer layer, ReconciledIndex index) {
        return layer.getIndexChecks().stream().filter(c -> c.index() == index).findFirst().orElseThrow();
    }

    @Test
    void correctingTheAluminum_reconcilesTheLayerAgainstThePrintedIndices() {
        SoilAnalysisLayer reviewed = reviewer.review(readWithLostComma(),
                edit(EditableLayerField.ALUMINUM, d("1.5")));

        assertThat(reviewed.getAluminum()).isEqualByComparingTo("1.5");
        assertThat(reviewed.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OK);
        IndexCheck aluminumSaturation = check(reviewed, ReconciledIndex.ALUMINUM_SATURATION);
        assertThat(aluminumSaturation.status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(aluminumSaturation.declared()).isEqualByComparingTo("73.2");
        assertThat(check(reviewed, ReconciledIndex.SUM_OF_BASES).declared()).isEqualByComparingTo("0.55");
    }

    /* Sem correção, os mesmos índices impressos acusam o Al lido errado. */
    @Test
    void confirmingAGranulometryOnlyLayer_keepsTheFractionsAndNeedsNoChemistry() {
        SoilAnalysisLayer granulometry = SoilAnalysisLayer.builder().id(11L).soilAnalysisId(2L).rowIndex(0)
                .depthFromCm(0).depthToCm(20).clayPercent(d("36")).sandPercent(d("26")).siltPercent(d("38"))
                .consistencyStatus(ConsistencyStatus.NOT_POSSIBLE).build();

        SoilAnalysisLayer confirmed = reviewer.review(granulometry, Map.of());

        assertThat(confirmed.getClayPercent()).isEqualByComparingTo("36");
        assertThat(confirmed.getSandPercent()).isEqualByComparingTo("26");
        assertThat(confirmed.getSiltPercent()).isEqualByComparingTo("38");
        assertThat(confirmed.getConsistencyStatus()).isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
        assertThat(confirmed.getOutOfRangeValues()).isEmpty();
    }

    @Test
    void confirmingWithoutChanges_keepsTheDivergenceOfTheMisreadAluminum() {
        SoilAnalysisLayer confirmed = reviewer.review(readWithLostComma(), Map.of());

        assertThat(confirmed.getConsistencyStatus()).isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(check(confirmed, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(confirmed.getEditedFields()).isEmpty();
    }

    @Test
    void theOriginalReadingIsKept_andTheFirstOriginalSurvivesASecondEdit() {
        SoilAnalysisLayer once = reviewer.review(readWithLostComma(),
                edit(EditableLayerField.ALUMINUM, d("1.6")));
        SoilAnalysisLayer twice = reviewer.review(once, edit(EditableLayerField.ALUMINUM, d("1.5")));

        assertThat(twice.getEditedFields()).containsOnlyKeys(EditableLayerField.ALUMINUM);
        assertThat(twice.getEditedFields().get(EditableLayerField.ALUMINUM)).isEqualByComparingTo("15");
    }

    /* 15 e 15.00 são o mesmo teor: voltar ao valor lido desfaz a edição. */
    @Test
    void goingBackToTheReadValue_withAnotherScale_undoesTheEdit() {
        SoilAnalysisLayer edited = reviewer.review(readWithLostComma(),
                edit(EditableLayerField.ALUMINUM, d("1.5")));
        SoilAnalysisLayer back = reviewer.review(edited, edit(EditableLayerField.ALUMINUM, d("15.00")));

        assertThat(back.getEditedFields()).isEmpty();
        assertThat(back.getAluminum()).isEqualByComparingTo("15");
    }

    /* K de 0,05 cmolc lido em mg/dm3 como se fosse cmolc: 19,55 passa do plausível (3). */
    @Test
    void correctingAnImplausibleValue_clearsTheRangeWarning() {
        SoilAnalysisLayer readInMilligrams = readWithLostComma().toBuilder()
                .aluminum(d("1.5"))
                .potassium(d("19.55"))
                .build();

        SoilAnalysisLayer before = reviewer.review(readInMilligrams, Map.of());
        assertThat(before.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OUT_OF_RANGE);
        assertThat(before.getOutOfRangeValues()).extracting(OutOfRangeValue::attribute)
                .containsExactly(PlausibleRange.POTASSIUM);

        SoilAnalysisLayer after = reviewer.review(readInMilligrams,
                edit(EditableLayerField.POTASSIUM, d("0.05")));
        assertThat(after.getOutOfRangeValues()).isEmpty();
        assertThat(after.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OK);
    }

    /* Apagar é informar que o laudo não traz o teor: sem Al não há m%, e o original fica guardado. */
    @Test
    void clearingAValue_recordsTheOriginalAndMakesTheIndexNotPossible() {
        Map<EditableLayerField, BigDecimal> clear = new EnumMap<>(EditableLayerField.class);
        clear.put(EditableLayerField.ALUMINUM, null);

        SoilAnalysisLayer reviewed = reviewer.review(readWithLostComma(), clear);

        assertThat(reviewed.getAluminum()).isNull();
        assertThat(reviewed.getEditedFields()).containsKey(EditableLayerField.ALUMINUM);
        assertThat(check(reviewed, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
    }

    /* O laudo não trazia Na: preencher guarda "não havia" (null) como original. */
    @Test
    void fillingAValueTheReportDidNotHave_keepsNullAsTheOriginal() {
        SoilAnalysisLayer reviewed = reviewer.review(readWithLostComma(),
                edit(EditableLayerField.SODIUM, d("0.02")));

        assertThat(reviewed.getSodium()).isEqualByComparingTo("0.02");
        assertThat(reviewed.getEditedFields()).containsEntry(EditableLayerField.SODIUM, null);
    }

    /*
     * O banco guarda pH com 2 casas e cátions com 4: mais casas seriam arredondadas
     * em silêncio. A revisão recusa e diz o limite, em vez de gravar outro número.
     */
    @Test
    void moreDecimalPlacesThanTheFieldKeeps_isRefused() {
        assertThatThrownBy(() -> reviewer.review(readWithLostComma(),
                edit(EditableLayerField.PH_WATER, d("5.125"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 casas");
        assertThatThrownBy(() -> reviewer.review(readWithLostComma(),
                edit(EditableLayerField.CALCIUM, d("2.12345"))))
                .hasMessageContaining("4 casas");
    }

    @Test
    void valueLargerThanTheFieldKeeps_isRefused() {
        assertThatThrownBy(() -> reviewer.review(readWithLostComma(),
                edit(EditableLayerField.PH_WATER, d("100"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("grande");
    }

    @Test
    void trailingZerosBeyondTheScale_areNotExtraPrecision() {
        SoilAnalysisLayer reviewed = reviewer.review(readWithLostComma(),
                edit(EditableLayerField.PH_WATER, d("5.200")));

        assertThat(reviewed.getPhWater()).isEqualByComparingTo("5.2");
    }

    @Test
    void negativeValue_isRefused() {
        assertThatThrownBy(() -> reviewer.review(readWithLostComma(),
                edit(EditableLayerField.CALCIUM, d("-0.1"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negativo");
    }

    // ── Leitura na unidade do laudo ──────────────────────────────────────────
    // O mesmo exercício impresso em mmolc/dm3 (Al 15 mmolc = 1,5 cmolc): a IA
    // leu "150" (vírgula perdida), gravado 15 cmolc; o agrônomo digita 15 mmolc.

    private static LayerReading mmolc(String value) {
        return new LayerReading(d(value), LayerReadingUnit.MMOLC_DM3);
    }

    private static SoilAnalysisLayer readInMillimoles() {
        return readWithLostComma().toBuilder()
                .readings(Map.of(EditableLayerField.ALUMINUM, mmolc("150"),
                        EditableLayerField.CALCIUM, mmolc("4")))
                .build();
    }

    @Test
    void correctionTypedInTheReportUnit_keepsTheReadingAndTheOriginalAsPrinted() {
        SoilAnalysisLayer reviewed = reviewer.review(readInMillimoles(),
                edit(EditableLayerField.ALUMINUM, d("1.5")),
                Map.of(EditableLayerField.ALUMINUM, mmolc("15")));

        assertThat(reviewed.getAluminum()).isEqualByComparingTo("1.5");
        assertThat(reviewed.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OK);
        assertThat(reviewed.getReadings()).containsEntry(EditableLayerField.ALUMINUM, mmolc("15"))
                .containsEntry(EditableLayerField.CALCIUM, mmolc("4"));
        assertThat(reviewed.getOriginalReadings()).containsExactly(Map.entry(EditableLayerField.ALUMINUM, mmolc("150")));
        assertThat(reviewed.getEditedFields()).containsEntry(EditableLayerField.ALUMINUM, d("15"));
    }

    /* A segunda correção não troca o original: "Lido" é sempre o que a IA leu. */
    @Test
    void secondCorrection_keepsTheFirstOriginalReading() {
        SoilAnalysisLayer once = reviewer.review(readInMillimoles(),
                edit(EditableLayerField.ALUMINUM, d("1.6")), Map.of(EditableLayerField.ALUMINUM, mmolc("16")));
        SoilAnalysisLayer twice = reviewer.review(once,
                edit(EditableLayerField.ALUMINUM, d("1.5")), Map.of(EditableLayerField.ALUMINUM, mmolc("15")));

        assertThat(twice.getOriginalReadings()).containsEntry(EditableLayerField.ALUMINUM, mmolc("150"));
        assertThat(twice.getReadings()).containsEntry(EditableLayerField.ALUMINUM, mmolc("15"));
    }

    @Test
    void typingTheReadValueBack_undoesTheCorrectionAndItsReading() {
        SoilAnalysisLayer corrected = reviewer.review(readInMillimoles(),
                edit(EditableLayerField.ALUMINUM, d("1.5")), Map.of(EditableLayerField.ALUMINUM, mmolc("15")));
        SoilAnalysisLayer restored = reviewer.review(corrected,
                edit(EditableLayerField.ALUMINUM, d("15")), Map.of(EditableLayerField.ALUMINUM, mmolc("150")));

        assertThat(restored.getEditedFields()).isEmpty();
        assertThat(restored.getOriginalReadings()).isEmpty();
        assertThat(restored.getReadings()).containsEntry(EditableLayerField.ALUMINUM, mmolc("150"));
    }

    /* Corrigido sem unidade, o número atual já não é "como impresso": a leitura sai, o original fica. */
    @Test
    void correctionWithoutUnit_dropsTheCurrentReadingButKeepsTheOriginal() {
        SoilAnalysisLayer reviewed = reviewer.review(readInMillimoles(),
                edit(EditableLayerField.ALUMINUM, d("1.5")));

        assertThat(reviewed.getReadings()).doesNotContainKey(EditableLayerField.ALUMINUM)
                .containsKey(EditableLayerField.CALCIUM);
        assertThat(reviewed.getOriginalReadings()).containsEntry(EditableLayerField.ALUMINUM, mmolc("150"));
    }

    @Test
    void readValueTypedBackWithoutUnit_restoresTheReadingAsPrinted() {
        SoilAnalysisLayer corrected = reviewer.review(readInMillimoles(),
                edit(EditableLayerField.ALUMINUM, d("1.5")), Map.of(EditableLayerField.ALUMINUM, mmolc("15")));
        SoilAnalysisLayer restored = reviewer.review(corrected, edit(EditableLayerField.ALUMINUM, d("15")));

        assertThat(restored.getEditedFields()).isEmpty();
        assertThat(restored.getReadings()).containsEntry(EditableLayerField.ALUMINUM, mmolc("150"));
    }
}
