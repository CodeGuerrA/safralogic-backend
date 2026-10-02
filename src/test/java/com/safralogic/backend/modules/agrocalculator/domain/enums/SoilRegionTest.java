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

    /*
     * MG (CALC-03): a 5ª Aproximação indica a saturação por bases e a
     * neutralização do Al com elevação de Ca+Mg. Nenhum dos dois avisa; o SMP avisa.
     */
    @Test
    void mg_aceitaOsDoisMetodosDaQuintaAproximacao() {
        assertThat(SoilRegion.ofUf("MG")).isEqualTo(SoilRegion.MINAS_GERAIS);
        assertThat(SoilRegion.MINAS_GERAIS.methodWarning(AgronomicMethod.LIMING_BASE_SATURATION)).isNull();
        assertThat(SoilRegion.MINAS_GERAIS.methodWarning(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM))
                .isNull();
        assertThat(SoilRegion.MINAS_GERAIS.methodWarning(AgronomicMethod.LIMING_SMP_INDEX)).contains("5ª Aproximação");
    }

    /* Em MG o gesso segue como antes (MG era Cerrado): sem aviso. */
    @Test
    void mg_gessoSemAviso() {
        assertThat(SoilRegion.MINAS_GERAIS.methodWarning(AgronomicMethod.GYPSUM_CLAY_CONTENT)).isNull();
    }

    /*
     * CALC-05: SP tem o gesso do Boletim 100 (IAC). Cada método de gesso avisa quando é
     * usado fora da região onde foi calibrado; o Sul não tem nenhum dos dois calibrado.
     */
    @Test
    void gessoDoBoletim100_ehOGessoDeSp() {
        assertThat(SoilRegion.SAO_PAULO.getGypsumMethod()).isEqualTo(AgronomicMethod.GYPSUM_BOLETIM_100);
        assertThat(SoilRegion.SAO_PAULO.methodWarning(AgronomicMethod.GYPSUM_BOLETIM_100)).isNull();
        assertThat(SoilRegion.CERRADO.getGypsumMethod()).isEqualTo(AgronomicMethod.GYPSUM_CLAY_CONTENT);
        assertThat(SoilRegion.MINAS_GERAIS.getGypsumMethod()).isEqualTo(AgronomicMethod.GYPSUM_CLAY_CONTENT);
        assertThat(SoilRegion.SOUTH.getGypsumMethod()).isNull();
    }

    @Test
    void gessoDoBoletim100ForaDeSp_avisaQueACalibracaoEhPaulista() {
        assertThat(SoilRegion.CERRADO.methodWarning(AgronomicMethod.GYPSUM_BOLETIM_100)).contains("São Paulo");
        assertThat(SoilRegion.MINAS_GERAIS.methodWarning(AgronomicMethod.GYPSUM_BOLETIM_100))
                .contains("Boletim 100");
        assertThat(SoilRegion.SOUTH.methodWarning(AgronomicMethod.GYPSUM_BOLETIM_100)).contains("São Paulo");
        assertThat(SoilRegion.UNDEFINED.methodWarning(AgronomicMethod.GYPSUM_BOLETIM_100)).isNull();
    }

    /* O gesso não é método de calagem: nunca recebe o aviso de calcário da região. */
    @Test
    void gessoNaoRecebeAvisoDeCalagem() {
        assertThat(SoilRegion.SAO_PAULO.methodWarning(AgronomicMethod.GYPSUM_CLAY_CONTENT))
                .doesNotContain("calcário");
    }

    @Test
    void metodoDeMinasForaDeMinas_avisaQualEOMetodoDaRegiao() {
        assertThat(SoilRegion.CERRADO.methodWarning(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM))
                .isEqualTo("Nesta região a indicação usual de calcário é pela saturação por bases.");
        assertThat(SoilRegion.SOUTH.methodWarning(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM))
                .contains("índice SMP");
    }
}
