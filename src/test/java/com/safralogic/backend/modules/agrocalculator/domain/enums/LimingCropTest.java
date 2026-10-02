package com.safralogic.backend.modules.agrocalculator.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Quadro 8.1 da 5ª Aproximação (CFSEMG, 1999, p. 48-50), conferido linha a linha
 * na imagem do manual: 62 linhas. Algumas conferências pontuais por grupo.
 */
class LimingCropTest {

    @Test
    void theWholeTableIsThere() {
        assertThat(LimingCrop.values()).hasSize(62);
    }

    @Test
    void rowsMatchTheManual() {
        assertRow(LimingCrop.COFFEE, 25, "3.5", 60);
        assertRow(LimingCrop.CORN_SORGHUM, 15, "2.0", 50);
        assertRow(LimingCrop.BEAN_SOYBEAN_GREEN_MANURE, 20, "2.0", 50);
        assertRow(LimingCrop.POTATO_SWEET_POTATO, 15, "2.0", 60);
        assertRow(LimingCrop.ROOT_VEGETABLES, 5, "3.0", 65);
        assertRow(LimingCrop.EUCALYPTUS_PLANTATION, 45, "1.0", 30);
        assertRow(LimingCrop.PASTURE_PANICUM_MARANDU, 25, "1.5", 45);
        assertThat(LimingCrop.CORN_SORGHUM.getMaxDosePerApplicationTons()).isEqualByComparingTo("6");
        assertThat(LimingCrop.SUGARCANE.getMaxDosePerApplicationTons()).isEqualByComparingTo("10");
        assertThat(LimingCrop.COFFEE.getMaxDosePerApplicationTons()).isNull();
    }

    private static void assertRow(LimingCrop crop, int mt, String x, int ve) {
        assertThat(crop.getMaxAluminumSaturation()).isEqualTo(mt);
        assertThat(crop.getRequiredCalciumMagnesium()).isEqualByComparingTo(x);
        assertThat(crop.getTargetBaseSaturation()).isEqualTo(ve);
    }
}
