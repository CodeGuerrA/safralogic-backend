package com.safralogic.backend.modules.soilanalysis.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;

/**
 * Converte o teor como o laudo imprime para a unidade canônica do sistema.
 * O fator de mg/dm3 muda por elemento (massa molar / valência x 10), por isso
 * não cabe no CationUnit, que carrega um fator único.
 */
class CationConcentrationConverterTest {

    private final CationConcentrationConverter converter = new CationConcentrationConverter();

    @Test
    void toCmolcPerDm3_potassiumInMgDm3_divideePeloEquivalente() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("117"), ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("0.2992"));
    }

    @Test
    void toCmolcPerDm3_calciumInMgDm3_usaOEquivalenteDoCalcio() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("501"), ExchangeableCation.CALCIUM, ReportedUnit.MG_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("2.5"));
    }

    @Test
    void toCmolcPerDm3_magnesiumInMgDm3_usaOEquivalenteDoMagnesio() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("121.5"), ExchangeableCation.MAGNESIUM, ReportedUnit.MG_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("1.0"));
    }

    @Test
    void toCmolcPerDm3_cmolcDm3_devolveOMesmoValor() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("2.5"), ExchangeableCation.CALCIUM, ReportedUnit.CMOLC_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("2.5"));
    }

    @Test
    void toCmolcPerDm3_mmolcDm3_multiplicaPorUmDecimo() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("25"), ExchangeableCation.CALCIUM, ReportedUnit.MMOLC_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("2.5"));
    }

    /** Erro que motiva a feature: o bruto em mg/dm3 é ~391x o valor real do K. */
    @Test
    void toCmolcPerDm3_potassiumInMgDm3_naoDevolveOValorBruto() {
        BigDecimal bruto = new BigDecimal("117");

        BigDecimal resultado = converter.toCmolcPerDm3(
                bruto, ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3);

        assertThat(resultado).isLessThan(BigDecimal.ONE);
        assertThat(resultado).isNotEqualByComparingTo(bruto);
    }

    @Test
    void potentialAcidityToCmolcPerDm3_mmolcDm3_multiplicaPorUmDecimo() {
        assertThat(converter.potentialAcidityToCmolcPerDm3(
                new BigDecimal("60"), ReportedUnit.MMOLC_DM3))
                .isEqualByComparingTo(new BigDecimal("6.0"));
    }

    @Test
    void potentialAcidityToCmolcPerDm3_cmolcDm3_devolveOMesmoValor() {
        assertThat(converter.potentialAcidityToCmolcPerDm3(
                new BigDecimal("6.0"), ReportedUnit.CMOLC_DM3))
                .isEqualByComparingTo(new BigDecimal("6.0"));
    }

    /** H+Al é titulação, não íon: não há equivalente para converter de mg/dm3. */
    @Test
    void potentialAcidityToCmolcPerDm3_mgDm3_retornaNullEmVezDeNumeroErrado() {
        assertThat(converter.potentialAcidityToCmolcPerDm3(
                new BigDecimal("1200"), ReportedUnit.MG_DM3))
                .isNull();
    }

    @Test
    void toCmolcPerDm3_nullValue_retornaNull() {
        assertThat(converter.toCmolcPerDm3(null, ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3))
                .isNull();
    }

    @Test
    void toCmolcPerDm3_zeroValue_retornaZero() {
        assertThat(converter.toCmolcPerDm3(
                BigDecimal.ZERO, ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3))
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void toCmolcPerDm3_negativeValue_lancaIllegalArgument() {
        assertThatThrownBy(() -> converter.toCmolcPerDm3(
                new BigDecimal("-1"), ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Argila em g/kg vira % dividindo por 10: 350 g/kg = 35%. */
    @Test
    void clayToPercent_gKg_divideePorDez() {
        assertThat(converter.clayToPercent(new BigDecimal("350"), ClayReportedUnit.G_KG))
                .isEqualByComparingTo(new BigDecimal("35.0"));
    }

    @Test
    void clayToPercent_percent_devolveOMesmoValor() {
        assertThat(converter.clayToPercent(new BigDecimal("28.4"), ClayReportedUnit.PERCENT))
                .isEqualByComparingTo(new BigDecimal("28.4"));
    }

    @Test
    void clayToPercent_nullValue_retornaNull() {
        assertThat(converter.clayToPercent(null, ClayReportedUnit.G_KG)).isNull();
    }

    // Inverso, para mostrar a faixa plausível na unidade que o agrônomo escolheu.
    @Test
    void fromCmolcPerDm3_toMmolc_multipliesByTen() {
        assertThat(converter.fromCmolcPerDm3(new BigDecimal("40"), ReportedUnit.MMOLC_DM3).toPlainString())
                .isEqualTo("400");
        assertThat(converter.fromCmolcPerDm3(new BigDecimal("0"), ReportedUnit.MMOLC_DM3).toPlainString())
                .isEqualTo("0");
    }

    @Test
    void fromCmolcPerDm3_toCmolc_keepsTheValue() {
        assertThat(converter.fromCmolcPerDm3(new BigDecimal("3"), ReportedUnit.CMOLC_DM3)).isEqualByComparingTo("3");
    }

    // mg/dm3 depende do peso equivalente de cada cátion: sem ele não há conversão honesta.
    @Test
    void fromCmolcPerDm3_toMilligrams_isRefused() {
        assertThatThrownBy(() -> converter.fromCmolcPerDm3(BigDecimal.ONE, ReportedUnit.MG_DM3))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
