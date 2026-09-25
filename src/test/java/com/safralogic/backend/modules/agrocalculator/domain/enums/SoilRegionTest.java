package com.safralogic.backend.modules.agrocalculator.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * O método de calagem varia por região: RS e SC usam o índice SMP; o Cerrado e
 * o Sudeste usam saturação por bases. Aplicar o método errado sem avisar é o
 * risco que este enum existe para evitar.
 */
class SoilRegionTest {

    @Test
    void ofUf_rsESc_saoRegiaoSul() {
        assertThat(SoilRegion.ofUf("RS")).isEqualTo(SoilRegion.SOUTH);
        assertThat(SoilRegion.ofUf("SC")).isEqualTo(SoilRegion.SOUTH);
    }

    @Test
    void ofUf_estadosDoCerrado_saoRegiaoCerrado() {
        assertThat(SoilRegion.ofUf("MG")).isEqualTo(SoilRegion.CERRADO);
        assertThat(SoilRegion.ofUf("GO")).isEqualTo(SoilRegion.CERRADO);
        assertThat(SoilRegion.ofUf("MT")).isEqualTo(SoilRegion.CERRADO);
    }

    /*
     * SP segue o Boletim 100 (IAC): calagem pela saturação por bases, como o
     * Cerrado, mas gesso com outro critério e outra dose. Tratá-lo como Cerrado
     * fazia a dose da Circular Técnica 32 sair sem aviso em SP.
     */
    @Test
    void ofUf_sp_ehRegiaoPropria() {
        assertThat(SoilRegion.ofUf("SP")).isEqualTo(SoilRegion.SAO_PAULO);
        assertThat(SoilRegion.SAO_PAULO.getLimingMethod())
                .isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
    }

    @Test
    void avisoDeMetodo_gessagemEmSp_avisaQueACalibracaoEhDoCerrado() {
        assertThat(SoilRegion.SAO_PAULO.methodWarning(AgronomicMethod.GYPSUM_CLAY_CONTENT))
                .contains("Cerrado");
    }

    @Test
    void avisoDeMetodo_saturacaoPorBasesEmSp_semAviso() {
        assertThat(SoilRegion.SAO_PAULO.methodWarning(AgronomicMethod.LIMING_BASE_SATURATION))
                .isNull();
    }

    @Test
    void ofUf_minusculoOuComEspaco_normaliza() {
        assertThat(SoilRegion.ofUf(" rs ")).isEqualTo(SoilRegion.SOUTH);
    }

    @Test
    void ofUf_ufDesconhecidaOuNula_ficaIndefinida() {
        assertThat(SoilRegion.ofUf(null)).isEqualTo(SoilRegion.UNDEFINED);
        assertThat(SoilRegion.ofUf("XX")).isEqualTo(SoilRegion.UNDEFINED);
    }

    @Test
    void metodoRecomendado_sulEhSmp_cerradoEhSaturacao() {
        assertThat(SoilRegion.SOUTH.getLimingMethod()).isEqualTo(AgronomicMethod.LIMING_SMP_INDEX);
        assertThat(SoilRegion.CERRADO.getLimingMethod())
                .isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
    }

    @Test
    void avisoDeMetodo_metodoBateComARegiao_semAviso() {
        assertThat(SoilRegion.SOUTH.methodWarning(AgronomicMethod.LIMING_SMP_INDEX)).isNull();
    }

    @Test
    void avisoDeMetodo_saturacaoPorBasesNoSul_avisaComOMetodoDaRegiao() {
        String warning = SoilRegion.SOUTH.methodWarning(AgronomicMethod.LIMING_BASE_SATURATION);

        assertThat(warning).contains("SMP");
        assertThat(warning).contains("RS");
    }

    @Test
    void avisoDeMetodo_smpNoCerrado_avisaAoContrario() {
        assertThat(SoilRegion.CERRADO.methodWarning(AgronomicMethod.LIMING_SMP_INDEX))
                .contains("saturação por bases");
    }

    @Test
    void avisoDeMetodo_regiaoIndefinida_naoInventaAviso() {
        assertThat(SoilRegion.UNDEFINED.methodWarning(AgronomicMethod.LIMING_SMP_INDEX)).isNull();
    }

    @Test
    void avisoDeMetodo_gessagemForaDoCerrado_avisaCalibracao() {
        assertThat(SoilRegion.SOUTH.methodWarning(AgronomicMethod.GYPSUM_CLAY_CONTENT))
                .contains("Cerrado");
    }
}
