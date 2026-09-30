package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy.ExtractionAccuracy.FieldCheck;
import com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy.ExtractionAccuracy.FieldGroup;

/**
 * O comparador do dataset-ouro (EXT-04), sem chamar a API: valor com 1 % de tolerância,
 * unidade e profundidade exatas, valor inventado é erro e camada que falta ou sobra conta
 * todos os campos dela como erro.
 */
class ExtractionAccuracyTest {

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static ExtractedValue cmolc(String value) {
        return new ExtractedValue(d(value), ReportedUnit.CMOLC_DM3);
    }

    private static ExtractedLayer camada(String calcium, ExtractedValue potassium, Integer from, String sodium) {
        return new ExtractedLayer(null, from, from == null ? null : from + 20, cmolc(calcium), cmolc("0.74"), potassium,
                sodium == null ? null : cmolc(sodium), cmolc("0.31"), cmolc("5.8"),
                new ExtractedClay(d("420"), ClayReportedUnit.G_KG), d("5.2"), null, d("24.0"), d("8.6"), d("2.93"),
                d("8.73"), d("33.6"), d("9.6"), null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private static ExtractedSoilReport laudo(ExtractedLayer... camadas) {
        return new ExtractedSoilReport("AGROLAB", "25/08/2026", "2026-1177", List.of(camadas), null, null);
    }

    private static final ExtractedValue K_94_MG = new ExtractedValue(d("94"), ReportedUnit.MG_DM3);

    private static FieldCheck campo(List<FieldCheck> checks, int layer, String field) {
        return checks.stream().filter(c -> c.layer() == layer && c.field().equals(field)).findFirst().orElseThrow();
    }

    @Test
    void leituraIgualAoGabarito_acertaTodosOsCampos() {
        List<FieldCheck> checks = ExtractionAccuracy.compare("agrolab", laudo(camada("1.95", K_94_MG, 0, null)),
                laudo(camada("1.95", K_94_MG, 0, null)));

        assertThat(checks).isNotEmpty().allMatch(FieldCheck::correct);
        // 6 teores + 10 unidades + identificação (4, com a página) + 14 outros + 4 índices + 2 extratores.
        assertThat(checks).hasSize(40);
    }

    @Test
    void valorDentroDe1PorCento_confere_eForaNaoConfere() {
        List<FieldCheck> dentro = ExtractionAccuracy.compare("a", laudo(camada("2.00", K_94_MG, 0, null)),
                laudo(camada("2.02", K_94_MG, 0, null)));
        List<FieldCheck> fora = ExtractionAccuracy.compare("a", laudo(camada("2.00", K_94_MG, 0, null)),
                laudo(camada("2.03", K_94_MG, 0, null)));

        assertThat(campo(dentro, 0, "calcium").correct()).isTrue();
        assertThat(campo(fora, 0, "calcium").correct()).isFalse();
        assertThat(campo(fora, 0, "calcium").group()).isEqualTo(FieldGroup.CATIONS);
    }

    @Test
    void unidadeTrocada_eErroMesmoComONumeroCerto() {
        List<FieldCheck> checks = ExtractionAccuracy.compare("a", laudo(camada("1.95", K_94_MG, 0, null)),
                laudo(camada("1.95", new ExtractedValue(d("94"), ReportedUnit.CMOLC_DM3), 0, null)));

        FieldCheck unidade = campo(checks, 0, "potassium.unit");
        assertThat(unidade.correct()).isFalse();
        assertThat(unidade.group()).isEqualTo(FieldGroup.UNITS);
        assertThat(campo(checks, 0, "potassium").correct()).isTrue();
    }

    @Test
    void valorInventadoOndeOLaudoNaoTraz_eErro() {
        List<FieldCheck> checks = ExtractionAccuracy.compare("a", laudo(camada("1.95", K_94_MG, 0, null)),
                laudo(camada("1.95", K_94_MG, 0, "0.05")));

        assertThat(campo(checks, 0, "sodium").correct()).isFalse();
        assertThat(campo(checks, 0, "sodium.unit").correct()).isFalse();
    }

    @Test
    void profundidadeDiferente_eErroExato() {
        List<FieldCheck> checks = ExtractionAccuracy.compare("a", laudo(camada("1.95", K_94_MG, 0, null)),
                laudo(camada("1.95", K_94_MG, 10, null)));

        assertThat(campo(checks, 0, "depthFromCm").correct()).isFalse();
        assertThat(campo(checks, 0, "depthFromCm").group()).isEqualTo(FieldGroup.IDENTIFICATION);
    }

    @Test
    void camadaQueFaltaOuSobra_contaTodosOsCamposComoErro() {
        ExtractedSoilReport duas = laudo(camada("1.95", K_94_MG, 0, null), camada("0.88", K_94_MG, 20, null));
        ExtractedSoilReport uma = laudo(camada("1.95", K_94_MG, 0, null));

        List<FieldCheck> faltou = ExtractionAccuracy.compare("a", duas, uma);
        List<FieldCheck> sobrou = ExtractionAccuracy.compare("a", uma, duas);

        assertThat(faltou.stream().filter(c -> c.layer() == 1)).hasSize(40).noneMatch(FieldCheck::correct);
        assertThat(sobrou.stream().filter(c -> c.layer() == 1)).hasSize(40).noneMatch(FieldCheck::correct);
    }

    @Test
    void resumo_calculaPorGrupoEConfereAsMetas() {
        List<FieldCheck> checks = ExtractionAccuracy.compare("a", laudo(camada("2.00", K_94_MG, 0, null)),
                laudo(camada("2.50", K_94_MG, 0, null)));

        AccuracyReport report = AccuracyReport.of(checks);

        // 1 de 6 teores errado: 83,3 %; unidades todas certas.
        assertThat(report.accuracy(FieldGroup.CATIONS)).isEqualByComparingTo("83.3");
        assertThat(report.accuracy(FieldGroup.UNITS)).isEqualByComparingTo("100.0");
        assertThat(report.meetsTargets()).isFalse();
        assertThat(report.errors()).singleElement().extracting(FieldCheck::field).isEqualTo("calcium");
    }
}
