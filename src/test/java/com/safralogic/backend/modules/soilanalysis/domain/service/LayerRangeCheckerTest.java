package com.safralogic.backend.modules.soilanalysis.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

/**
 * As faixas pegam erro grosseiro de leitura (unidade trocada, vírgula perdida,
 * coluna vizinha) sem marcar solo extremo verdadeiro. Os oráculos "não marca"
 * são valores publicados de solos brasileiros reais; os oráculos "marca" são
 * os erros de leitura que o card descreve.
 */
class LayerRangeCheckerTest {

    private final LayerRangeChecker checker = new LayerRangeChecker(new CationConcentrationConverter());

    @Test
    void check_camadaTipicaDoCerrado_naoMarcaNada() {
        assertThat(checker.check(new Layer().build())).isEmpty();
    }

    @Test
    void check_camadaSemNenhumValor_naoMarcaNada() {
        assertThat(checker.check(new ExtractedLayer(null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null))).isEmpty();
    }

    /*
     * Card do EXT-02: K 117 mg/dm3 lido como cmolc/dm3 vira 117 cmolc, 39 vezes
     * o maior K publicado. Relido em mg/dm3 dá 117 / 391 = 0,30 cmolc — plausível;
     * em mmolc daria 11,7 — ainda fora. Só mg/dm3 é sugerido.
     */
    @Test
    void check_potassioEmMgLidoComoCmolc_marcaESugereMg() {
        List<OutOfRangeValue> result = checker.check(new Layer()
                .potassium(new ExtractedValue(new BigDecimal("117"), ReportedUnit.CMOLC_DM3)).build());

        assertThat(result).singleElement().satisfies(v -> {
            assertThat(v.attribute()).isEqualTo(PlausibleRange.POTASSIUM);
            assertThat(v.value()).isEqualByComparingTo("117");
            assertThat(v.minimum()).isEqualByComparingTo("0");
            assertThat(v.maximum()).isEqualByComparingTo("3");
            assertThat(v.suspectedUnits()).containsExactly("MG_DM3");
        });
    }

    /* K 4,5 mmolc/dm3 (0,45 cmolc) lido como cmolc: mmolc e mg ficam ambos plausíveis. */
    @Test
    void check_potassioEmMmolcLidoComoCmolc_sugereMmolcEMg() {
        List<OutOfRangeValue> result = checker.check(new Layer()
                .potassium(new ExtractedValue(new BigDecimal("4.5"), ReportedUnit.CMOLC_DM3)).build());

        assertThat(result).singleElement()
                .satisfies(v -> assertThat(v.suspectedUnits()).containsExactly("MMOLC_DM3", "MG_DM3"));
    }

    @Test
    void check_potassioEmMgDeclaradoCorretamente_naoMarca() {
        assertThat(checker.check(new Layer()
                .potassium(new ExtractedValue(new BigDecimal("150"), ReportedUnit.MG_DM3)).build()))
                .isEmpty();
    }

    @Test
    void check_potassioNoLimiteSuperior_naoMarca() {
        assertThat(checker.check(new Layer()
                .potassium(new ExtractedValue(new BigDecimal("3"), ReportedUnit.CMOLC_DM3)).build()))
                .isEmpty();
    }

    /* Várzeas de Sousa (PB), horizonte B de solo sódico: Na 15,8 cmolc/kg, PST 75 (RBCS). */
    @Test
    void check_sodioDeSoloSodicoReal_naoMarca() {
        assertThat(checker.check(new Layer()
                .sodium(new ExtractedValue(new BigDecimal("15.8"), ReportedUnit.CMOLC_DM3)).build()))
                .isEmpty();
    }

    /* Solos com argila de atividade alta do Acre: Al3+ até 13,7 cmolc/kg no horizonte B. */
    @Test
    void check_aluminioDoAcreReal_naoMarca() {
        assertThat(checker.check(new Layer()
                .aluminum(new ExtractedValue(new BigDecimal("13.7"), ReportedUnit.CMOLC_DM3)).build()))
                .isEmpty();
    }

    /* Classe "very strongly alkaline" (> 9,0) do Soil Survey Manual existe em solo sódico. */
    @Test
    void check_phDeSoloSodico_naoMarca() {
        assertThat(checker.check(new Layer().phWater(new BigDecimal("9.5")).build())).isEmpty();
    }

    /* Vírgula perdida na leitura: 5,4 vira 54. Não há unidade a sugerir. */
    @Test
    void check_phSemVirgula_marcaSemSugerirUnidade() {
        assertThat(checker.check(new Layer().phWater(new BigDecimal("54")).build()))
                .singleElement().satisfies(v -> {
                    assertThat(v.attribute()).isEqualTo(PlausibleRange.PH_WATER);
                    assertThat(v.suspectedUnits()).isEmpty();
                });
    }

    @Test
    void check_phAbaixoDoMinimo_marca() {
        assertThat(checker.check(new Layer().phWater(new BigDecimal("2.5")).build()))
                .extracting(OutOfRangeValue::attribute).containsExactly(PlausibleRange.PH_WATER);
    }

    /* O tampão SMP começa em pH 7,5; a suspensão com solo não passa dele. */
    @Test
    void check_smpAcimaDoPhDoTampao_marca() {
        assertThat(checker.check(new Layer().smpIndex(new BigDecimal("7.8")).build()))
                .extracting(OutOfRangeValue::attribute).containsExactly(PlausibleRange.SMP_INDEX);
        assertThat(checker.check(new Layer().smpIndex(new BigDecimal("7.1")).build())).isEmpty();
    }

    /* Argila em g/kg lida como %: 350 % é impossível; relida em g/kg dá 35 %. */
    @Test
    void check_argilaEmGKgLidaComoPercent_marcaESugereGKg() {
        assertThat(checker.check(new Layer()
                .clay(new ExtractedClay(new BigDecimal("350"), ClayReportedUnit.PERCENT)).build()))
                .singleElement().satisfies(v -> {
                    assertThat(v.attribute()).isEqualTo(PlausibleRange.CLAY);
                    assertThat(v.value()).isEqualByComparingTo("350");
                    assertThat(v.suspectedUnits()).containsExactly("G_KG");
                });
    }

    /* H+Al 60 mmolc/dm3 lido como cmolc: relido em mmolc dá 6,0 cmolc. */
    @Test
    void check_acidezPotencialEmMmolcLidaComoCmolc_marcaESugereMmolc() {
        assertThat(checker.check(new Layer()
                .potentialAcidity(new ExtractedValue(new BigDecimal("60"), ReportedUnit.CMOLC_DM3)).build()))
                .singleElement().satisfies(v -> {
                    assertThat(v.attribute()).isEqualTo(PlausibleRange.POTENTIAL_ACIDITY);
                    assertThat(v.suspectedUnits()).containsExactly("MMOLC_DM3");
                });
    }

    /* H+Al em mg/dm3 não tem conversão (é titulação); sem valor canônico, não há o que conferir. */
    @Test
    void check_acidezPotencialEmMg_naoMarca() {
        assertThat(checker.check(new Layer()
                .potentialAcidity(new ExtractedValue(new BigDecimal("1200"), ReportedUnit.MG_DM3)).build()))
                .isEmpty();
    }

    /* Acima de 80 g/kg de C orgânico (≈ 138 g/kg de MO) o SiBCS já chama de material orgânico. */
    // EXT-07: areia + silte + argila (35 % na camada típica) somam perto de 100 %.

    private static ExtractedClay gKg(String value) {
        return new ExtractedClay(new BigDecimal(value), ClayReportedUnit.G_KG);
    }

    @Test
    void check_texturaQueSoma100_naoMarca() {
        assertThat(checker.check(new Layer().sand(gKg("450")).silt(gKg("200")).build())).isEmpty();
    }

    @Test
    void check_texturaNosLimitesDe98e102_naoMarca() {
        assertThat(checker.check(new Layer().sand(gKg("430")).silt(gKg("200")).build())).isEmpty();
        assertThat(checker.check(new Layer().sand(gKg("470")).silt(gKg("200")).build())).isEmpty();
    }

    @Test
    void check_texturaQueNaoFecha_marcaASoma() {
        // Areia lida da coluna vizinha: 35 + 30 + 20 = 85 %.
        assertThat(checker.check(new Layer().sand(gKg("300")).silt(gKg("200")).build()))
                .singleElement()
                .satisfies(fora -> {
                    assertThat(fora.attribute()).isEqualTo(PlausibleRange.TEXTURE_SUM);
                    assertThat(fora.value()).isEqualByComparingTo("85");
                });
    }

    @Test
    void check_semAsTresFracoes_naoConfereATextura() {
        assertThat(checker.check(new Layer().sand(gKg("100")).build())).isEmpty();
    }

    @Test
    void check_materiaOrganicaAcimaDoLimiteMineral_marca() {
        assertThat(checker.check(new Layer().organicMatter(new BigDecimal("250")).build()))
                .extracting(OutOfRangeValue::attribute).containsExactly(PlausibleRange.ORGANIC_MATTER);
    }

    @Test
    void check_saturacoesDeclaradasAcimaDeCem_marcaAsDuas() {
        assertThat(checker.check(new Layer()
                .declaredBaseSaturation(new BigDecimal("400"))
                .declaredAluminumSaturation(new BigDecimal("101")).build()))
                .extracting(OutOfRangeValue::attribute)
                .containsExactly(PlausibleRange.BASE_SATURATION, PlausibleRange.ALUMINUM_SATURATION);
    }

    /* Camada com vários valores ruins: um aviso por campo, na ordem da tabela de faixas. */
    @Test
    void check_variosForaDaFaixa_listaUmPorCampoNaOrdemDaTabela() {
        assertThat(checker.check(new Layer()
                .calcium(new ExtractedValue(new BigDecimal("501"), ReportedUnit.CMOLC_DM3))
                .phWater(new BigDecimal("54")).build()))
                .extracting(OutOfRangeValue::attribute)
                .containsExactly(PlausibleRange.PH_WATER, PlausibleRange.CALCIUM);
    }

    /** Camada típica de Latossolo do Cerrado, com os campos alteráveis um a um. */
    private static final class Layer {
        private ExtractedValue calcium = cmolc("2.5");
        private ExtractedValue magnesium = cmolc("1.2");
        private ExtractedValue potassium = cmolc("0.3");
        private ExtractedValue sodium;
        private ExtractedValue aluminum = cmolc("0.4");
        private ExtractedValue potentialAcidity = cmolc("6.0");
        private ExtractedClay clay = new ExtractedClay(new BigDecimal("350"), ClayReportedUnit.G_KG);
        private BigDecimal phWater = new BigDecimal("5.4");
        private BigDecimal smpIndex;
        private BigDecimal organicMatter = new BigDecimal("32");
        private BigDecimal declaredBaseSaturation = new BigDecimal("40.0");
        private BigDecimal declaredAluminumSaturation = new BigDecimal("9.1");
        private ExtractedClay sand;
        private ExtractedClay silt;

        private static ExtractedValue cmolc(String value) {
            return new ExtractedValue(new BigDecimal(value), ReportedUnit.CMOLC_DM3);
        }

        Layer calcium(ExtractedValue v) { calcium = v; return this; }
        Layer potassium(ExtractedValue v) { potassium = v; return this; }
        Layer sodium(ExtractedValue v) { sodium = v; return this; }
        Layer aluminum(ExtractedValue v) { aluminum = v; return this; }
        Layer potentialAcidity(ExtractedValue v) { potentialAcidity = v; return this; }
        Layer clay(ExtractedClay v) { clay = v; return this; }
        Layer phWater(BigDecimal v) { phWater = v; return this; }
        Layer smpIndex(BigDecimal v) { smpIndex = v; return this; }
        Layer organicMatter(BigDecimal v) { organicMatter = v; return this; }
        Layer declaredBaseSaturation(BigDecimal v) { declaredBaseSaturation = v; return this; }
        Layer declaredAluminumSaturation(BigDecimal v) { declaredAluminumSaturation = v; return this; }
        Layer sand(ExtractedClay v) { sand = v; return this; }
        Layer silt(ExtractedClay v) { silt = v; return this; }

        ExtractedLayer build() {
            return new ExtractedLayer(null, 0, 20, calcium, magnesium, potassium, sodium, aluminum,
                    potentialAcidity, clay, phWater, smpIndex, organicMatter, null,
                    new BigDecimal("4.0"), new BigDecimal("10.0"), declaredBaseSaturation,
                    declaredAluminumSaturation, null, null, null, null, null, null, null, null, null, null, sand, silt, null, null);
        }
    }

    // A faixa que a calculadora mostra ao lado de cada teor, na unidade escolhida.
    @Test
    void rangesIn_mmolc_convertsOnlyTheChargeBasedAttributes() {
        List<ReportedRange> ranges = checker.rangesIn(ReportedUnit.MMOLC_DM3);

        assertThat(ranges).extracting(ReportedRange::attribute).containsExactly(PlausibleRange.values());
        assertThat(maximumOf(ranges, PlausibleRange.CALCIUM)).isEqualTo("400");
        assertThat(maximumOf(ranges, PlausibleRange.POTASSIUM)).isEqualTo("30");
        assertThat(maximumOf(ranges, PlausibleRange.POTENTIAL_ACIDITY)).isEqualTo("300");
        assertThat(maximumOf(ranges, PlausibleRange.SMP_INDEX)).isEqualTo("7.5");
        assertThat(maximumOf(ranges, PlausibleRange.CLAY)).isEqualTo("100");
    }

    @Test
    void rangesIn_cmolc_isTheCanonicalTable() {
        List<ReportedRange> ranges = checker.rangesIn(ReportedUnit.CMOLC_DM3);

        for (PlausibleRange range : PlausibleRange.values()) {
            assertThat(maximumOf(ranges, range)).isEqualTo(range.getMaximum().toPlainString());
        }
    }

    private static String maximumOf(List<ReportedRange> ranges, PlausibleRange attribute) {
        return ranges.stream().filter(r -> r.attribute() == attribute).findFirst().orElseThrow()
                .maximum().toPlainString();
    }
}
