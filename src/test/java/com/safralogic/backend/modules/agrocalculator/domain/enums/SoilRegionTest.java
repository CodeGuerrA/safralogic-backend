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
        assertThat(SoilRegion.ofUf("RS")).isEqualTo(SoilRegion.SUL);
        assertThat(SoilRegion.ofUf("SC")).isEqualTo(SoilRegion.SUL);
    }

    @Test
    void ofUf_estadosDoCerrado_saoRegiaoCerrado() {
        assertThat(SoilRegion.ofUf("MG")).isEqualTo(SoilRegion.CERRADO);
        assertThat(SoilRegion.ofUf("GO")).isEqualTo(SoilRegion.CERRADO);
        assertThat(SoilRegion.ofUf("MT")).isEqualTo(SoilRegion.CERRADO);
    }

    @Test
    void ofUf_minusculoOuComEspaco_normaliza() {
        assertThat(SoilRegion.ofUf(" rs ")).isEqualTo(SoilRegion.SUL);
    }

    @Test
    void ofUf_ufDesconhecidaOuNula_ficaIndefinida() {
        assertThat(SoilRegion.ofUf(null)).isEqualTo(SoilRegion.NAO_DEFINIDA);
        assertThat(SoilRegion.ofUf("XX")).isEqualTo(SoilRegion.NAO_DEFINIDA);
    }

    @Test
    void metodoRecomendado_sulEhSmp_cerradoEhSaturacao() {
        assertThat(SoilRegion.SUL.getMetodoDeCalagem()).isEqualTo(AgronomicMethod.LIMING_SMP_INDEX);
        assertThat(SoilRegion.CERRADO.getMetodoDeCalagem())
                .isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
    }

    @Test
    void avisoDeMetodo_metodoBateComARegiao_semAviso() {
        assertThat(SoilRegion.SUL.avisoDeMetodo(AgronomicMethod.LIMING_SMP_INDEX)).isNull();
    }

    @Test
    void avisoDeMetodo_saturacaoPorBasesNoSul_avisaComOMetodoDaRegiao() {
        String aviso = SoilRegion.SUL.avisoDeMetodo(AgronomicMethod.LIMING_BASE_SATURATION);

        assertThat(aviso).contains("SMP");
        assertThat(aviso).contains("RS");
    }

    @Test
    void avisoDeMetodo_smpNoCerrado_avisaAoContrario() {
        assertThat(SoilRegion.CERRADO.avisoDeMetodo(AgronomicMethod.LIMING_SMP_INDEX))
                .contains("saturação por bases");
    }

    @Test
    void avisoDeMetodo_regiaoIndefinida_naoInventaAviso() {
        assertThat(SoilRegion.NAO_DEFINIDA.avisoDeMetodo(AgronomicMethod.LIMING_SMP_INDEX)).isNull();
    }

    @Test
    void avisoDeMetodo_gessagemForaDoCerrado_avisaCalibracao() {
        assertThat(SoilRegion.SUL.avisoDeMetodo(AgronomicMethod.GYPSUM_CLAY_CONTENT))
                .contains("Cerrado");
    }
}
