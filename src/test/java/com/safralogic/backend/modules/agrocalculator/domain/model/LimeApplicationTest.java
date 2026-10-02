package com.safralogic.backend.modules.agrocalculator.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;

/**
 * QC = NC × SC/100 × PF/20 (Embrapa, 2021, cap. 9, p. 170; mesma regra da 5ª
 * Aproximação, CFSEMG 1999, cap. 8). A NC dos
 * manuais vale para 0-20 cm em área total; a quantidade aplicada se ajusta à
 * profundidade de incorporação e à fração da superfície que recebe o calcário.
 * O manual RS/SC 2016 (cap. 3) usa a mesma proporção: 0-30 cm = 1,5 × a dose.
 */
class LimeApplicationTest {

    @Test
    void standard_zeroAVinteCmEmAreaTotal_naoAlteraADose() {
        LimeApplication standard = LimeApplication.of(null, null);

        assertThat(standard.incorporationDepthCm()).isEqualByComparingTo("20");
        assertThat(standard.coveredSurfacePercent()).isEqualByComparingTo("100");
        assertThat(standard.apply(new BigDecimal("3.75"), BigDecimal.ONE)).isEqualByComparingTo("3.75");
    }

    /* Manual RS/SC 2016, cap. 3: corrigir 0-30 cm com 1,5 vez a dose de 0-20 cm. */
    @Test
    void apply_trintaCm_umaVezEMeia() {
        LimeApplication thirtyCm = LimeApplication.of(new BigDecimal("30"), null);

        assertThat(thirtyCm.depthFactor()).isEqualByComparingTo("1.5");
        assertThat(thirtyCm.apply(new BigDecimal("3"), BigDecimal.ONE)).isEqualByComparingTo("4.5");
    }

    /* Aplicação em faixa (75 %) e em superfície (5 cm), exemplo do café da 5ª Aproximação. */
    @Test
    void apply_faixaDe75PorCentoACincoCm_multiplicaOsDoisFatores() {
        LimeApplication band = LimeApplication.of(new BigDecimal("5"), new BigDecimal("75"));

        assertThat(band.surfaceFactor()).isEqualByComparingTo("0.75");
        assertThat(band.depthFactor()).isEqualByComparingTo("0.25");
        assertThat(band.apply(new BigDecimal("4"), BigDecimal.ONE)).isEqualByComparingTo("0.75");
    }

    @ParameterizedTest
    @CsvSource({ "4.9, 100", "40.1, 100", "20, 0.9", "20, 100.1", "20, 0" })
    void of_foraDaFaixaDoSistema_lanca(String depth, String surface) {
        assertThatThrownBy(() -> LimeApplication.of(new BigDecimal(depth), new BigDecimal(surface)))
                .isInstanceOf(AgroCalculationBusinessException.class);
    }

    @ParameterizedTest
    @CsvSource({ "5, 1", "40, 100" })
    void of_nosLimites_aceita(String depth, String surface) {
        assertThat(LimeApplication.of(new BigDecimal(depth), new BigDecimal(surface))).isNotNull();
    }
}
