package com.safralogic.backend.modules.soilanalysis.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;

/**
 * A revisão na unidade do laudo (EXT-08): o agrônomo corrige o número como está
 * impresso e o backend converte com o mesmo conversor da extração. Oráculo: os
 * pesos equivalentes do ExchangeableCation (K 391,0 mg por cmolc; Ca 200,4) e
 * 1 cmolc = 10 mmolc; argila 10 g/kg = 1 %.
 */
class LayerReadingConverterTest {

    private final LayerReadingConverter converter = new LayerReadingConverter(new CationConcentrationConverter());

    private static LayerReading reading(String value, LayerReadingUnit unit) {
        return new LayerReading(new BigDecimal(value), unit);
    }

    @Test
    void potassiumInMilligrams_usesItsOwnEquivalentWeight() {
        // 78 / 391,0 = 0,19949 → 0,1995 (4 casas, a escala da coluna)
        assertThat(converter.toCanonical(EditableLayerField.POTASSIUM, reading("78", LayerReadingUnit.MG_DM3)))
                .isEqualByComparingTo("0.1995");
        // 400 / 200,4 = 1,99601 → 1,9960
        assertThat(converter.toCanonical(EditableLayerField.CALCIUM, reading("400", LayerReadingUnit.MG_DM3)))
                .isEqualByComparingTo("1.9960");
    }

    @Test
    void millimolesOfCharge_areDividedByTen() {
        assertThat(converter.toCanonical(EditableLayerField.MAGNESIUM, reading("8", LayerReadingUnit.MMOLC_DM3)))
                .isEqualByComparingTo("0.8");
        assertThat(converter.toCanonical(EditableLayerField.POTENTIAL_ACIDITY,
                reading("52", LayerReadingUnit.MMOLC_DM3))).isEqualByComparingTo("5.2");
    }

    @Test
    void canonicalUnit_keepsTheNumber() {
        assertThat(converter.toCanonical(EditableLayerField.ALUMINUM, reading("1.5", LayerReadingUnit.CMOLC_DM3)))
                .isEqualByComparingTo("1.5");
        assertThat(converter.toCanonical(EditableLayerField.CLAY_PERCENT, reading("35", LayerReadingUnit.PERCENT)))
                .isEqualByComparingTo("35");
    }

    @Test
    void clayInGramsPerKilogram_becomesPercent() {
        assertThat(converter.toCanonical(EditableLayerField.CLAY_PERCENT, reading("350", LayerReadingUnit.G_KG)))
                .isEqualByComparingTo("35");
    }

    /* H+Al é titulação: em mg/dm³ não há peso equivalente — recusar em vez de inventar número. */
    @Test
    void potentialAcidityInMilligrams_isRefused() {
        assertThatThrownBy(() -> converter.toCanonical(EditableLayerField.POTENTIAL_ACIDITY,
                reading("52", LayerReadingUnit.MG_DM3)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("acidez potencial (H+Al)");
    }

    /* Unidade que não é do campo (argila em cmolc, K em %, pH com unidade) é erro de quem chamou. */
    @Test
    void unitThatDoesNotBelongToTheField_isRefused() {
        assertThatThrownBy(() -> converter.toCanonical(EditableLayerField.CLAY_PERCENT,
                reading("35", LayerReadingUnit.CMOLC_DM3))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> converter.toCanonical(EditableLayerField.POTASSIUM,
                reading("0.2", LayerReadingUnit.PERCENT))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> converter.toCanonical(EditableLayerField.PH_WATER,
                reading("5.5", LayerReadingUnit.PERCENT))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void negativeReading_isRefused() {
        assertThatThrownBy(() -> converter.toCanonical(EditableLayerField.POTASSIUM,
                reading("-1", LayerReadingUnit.MG_DM3))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptedUnits_arePerField() {
        assertThat(converter.acceptedUnits(EditableLayerField.POTASSIUM))
                .containsExactly(LayerReadingUnit.CMOLC_DM3, LayerReadingUnit.MMOLC_DM3, LayerReadingUnit.MG_DM3);
        assertThat(converter.acceptedUnits(EditableLayerField.POTENTIAL_ACIDITY))
                .containsExactly(LayerReadingUnit.CMOLC_DM3, LayerReadingUnit.MMOLC_DM3);
        assertThat(converter.acceptedUnits(EditableLayerField.CLAY_PERCENT))
                .containsExactly(LayerReadingUnit.PERCENT, LayerReadingUnit.G_KG);
        assertThat(converter.acceptedUnits(EditableLayerField.PH_WATER)).isEmpty();
    }
}
