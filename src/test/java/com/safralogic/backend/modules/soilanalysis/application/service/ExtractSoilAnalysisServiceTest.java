package com.safralogic.backend.modules.soilanalysis.application.service;

import com.safralogic.backend.modules.agrocalculator.infrastructure.adapter.SoilSampleCationComplexCalculator;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisExtractedEvent;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LabDivergenceWindow;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionMetricsPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionQualityPort;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerListPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;
import com.safralogic.backend.modules.soilanalysis.domain.dto.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReconciler;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExtractSoilAnalysisServiceTest {

    @Mock private SoilReportExtractionPort extractionPort;
    @Mock private SoilAnalysisExtractionWriter writer;
    @Mock private FindSoilAnalysisService findSoilAnalysisService;
    @Mock private GetSoilAnalysisPdfService getPdfService;
    @Mock private SoilAnalysisSavePort savePort;
    @Mock private ExtractionMetricsPort metrics;
    @Mock private ExtractionQualityPort quality;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private SoilAnalysisLayerListPort layerListPort;
    @Mock private SoilReportPersonalTermsLoader termsLoader;

    private ExtractSoilAnalysisService service;

    @BeforeEach
    void setUp() {
        service = new ExtractSoilAnalysisService(
                extractionPort, writer, findSoilAnalysisService, getPdfService,
                savePort, new CationConcentrationConverter(), new LayerReconciler(new SoilSampleCationComplexCalculator()),
                new LayerRangeChecker(new CationConcentrationConverter()), JsonMapper.builder().build(), metrics, quality, eventPublisher, layerListPort, termsLoader);

        given(findSoilAnalysisService.execute(1L))
                .willReturn(SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k").build());
        given(getPdfService.execute("k")).willReturn(new ByteArrayInputStream("pdf".getBytes()));
    }

    private static ExtractedValue cmolc(String v) {
        return new ExtractedValue(new BigDecimal(v), ReportedUnit.CMOLC_DM3);
    }

    private static ExtractedSoilReport laudo(ExtractedValue potassio,
            BigDecimal sb, BigDecimal ctc, BigDecimal v) {
        return new ExtractedSoilReport("Lab X", "2026-08-01", "P-1",
                List.of(new ExtractedLayer(null, 0, 20,
                        cmolc("2.5"), cmolc("1.2"), potassio, null, cmolc("0.4"), cmolc("6.0"),
                        new ExtractedClay(new BigDecimal("350"), ClayReportedUnit.G_KG),
                        new BigDecimal("5.4"), null, null, null, sb, ctc, v, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)), null, null);
    }

    @SuppressWarnings("unchecked")
    private List<SoilAnalysisLayer> camadasGravadas() {
        ArgumentCaptor<List<SoilAnalysisLayer>> captor = ArgumentCaptor.forClass(List.class);
        verify(writer).replace(eq(1L), captor.capture(), any());
        return captor.getValue();
    }

    /**
     * Laudo de granulometria: o laboratório imprime só areia, silte e argila, sem nenhum teor químico. Tem de ser
     * lido e gravado, porque é dele que vêm as frações da classe AD do ZARC (a química de rotina traz só a argila).
     */
    @Test
    void execute_laudoSoDeGranulometria_gravaAsTresFracoesSemQuimica() {
        ExtractedLayer rasa = new ExtractedLayer(null, 0, 20, null, null, null, null, null, null,
                new ExtractedClay(new BigDecimal("360"), ClayReportedUnit.G_KG), null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                new ExtractedClay(new BigDecimal("260"), ClayReportedUnit.G_KG),
                new ExtractedClay(new BigDecimal("380"), ClayReportedUnit.G_KG), 1, "0-20 cm");
        given(extractionPort.extract(any(), any())).willReturn(
                new ExtractedSoilReport("Lab Granulometria", "2023-03-01", null, List.of(rasa), null, null));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> salvo = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(writer).replace(eq(1L), anyList(), salvo.capture());
        assertThat(salvo.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.EXTRACTED);
        assertThat(salvo.getValue().getRawExtraction()).contains("2023-03-01");
        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getClayPercent()).isEqualByComparingTo("36");
        assertThat(camada.getSandPercent()).isEqualByComparingTo("26");
        assertThat(camada.getSiltPercent()).isEqualByComparingTo("38");
        assertThat(camada.getCalcium()).isNull();
        assertThat(camada.getPotassium()).isNull();
        // 36 + 26 + 38 = 100 %: a textura confere, e sem teores químicos não há o que reconciliar.
        assertThat(camada.getOutOfRangeValues()).isEmpty();
        assertThat(camada.getConsistencyStatus()).isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
    }

    /* Reprocessar com force apaga as camadas revisadas: o laudo não pode continuar dizendo quem revisou. */
    @Test
    void execute_laudoRevisado_voltaAExtraidoSemAutorDaRevisao() {
        given(findSoilAnalysisService.execute(1L)).willReturn(SoilAnalysis.builder().id(1L).fieldId(9L)
                .objectKey("k").extractionStatus(ExtractionStatus.REVIEWED).reviewedBy("agronomo-1")
                .reviewedAt(LocalDateTime.of(2026, 9, 28, 10, 0)).build());
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> salvo = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(writer).replace(eq(1L), anyList(), salvo.capture());
        assertThat(salvo.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.EXTRACTED);
        assertThat(salvo.getValue().getReviewedBy()).isNull();
        assertThat(salvo.getValue().getReviewedAt()).isNull();
    }

    /* EXT-06: a versão do prompt que leu o laudo fica gravada ao lado do modelo. */
    @Test
    void execute_gravaAVersaoDoPrompt() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null).withPromptVersion("v2"));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> salvo = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(writer).replace(eq(1L), anyList(), salvo.capture());
        assertThat(salvo.getValue().getPromptVersion()).isEqualTo("v2");
    }

    @Test
    void execute_potassiumInMgDm3_gravaEmCmolc() {
        given(extractionPort.extract(any(), any())).willReturn(
                laudo(new ExtractedValue(new BigDecimal("117"), ReportedUnit.MG_DM3), null, null, null));

        service.execute(1L, "agronomo-1");

        assertThat(camadasGravadas().get(0).getPotassium())
                .isEqualByComparingTo(new BigDecimal("0.2992"));
    }

    /* A revisão (EXT-08) mostra o número como impresso: a leitura fica gravada ao lado do canônico. */
    @Test
    void execute_gravaCadaTeorComoOLaudoImprime() {
        given(extractionPort.extract(any(), any())).willReturn(
                laudo(new ExtractedValue(new BigDecimal("117"), ReportedUnit.MG_DM3), null, null, null));

        service.execute(1L, "agronomo-1");

        Map<EditableLayerField, LayerReading> leituras = camadasGravadas().get(0).getReadings();
        assertThat(leituras)
                .containsEntry(EditableLayerField.POTASSIUM,
                        new LayerReading(new BigDecimal("117"), LayerReadingUnit.MG_DM3))
                .containsEntry(EditableLayerField.CALCIUM,
                        new LayerReading(new BigDecimal("2.5"), LayerReadingUnit.CMOLC_DM3))
                .containsEntry(EditableLayerField.CLAY_PERCENT,
                        new LayerReading(new BigDecimal("350"), LayerReadingUnit.G_KG))
                .doesNotContainKey(EditableLayerField.SODIUM);
    }

    /* H+Al em mg/dm³ não se converte e vira ausente; a leitura também não fica, para não sugerir valor. */
    @Test
    void execute_teorDescartadoNaoGuardaLeitura() {
        given(extractionPort.extract(any(), any())).willReturn(new ExtractedSoilReport("Lab X", "2026-08-01", "P-1",
                List.of(new ExtractedLayer(null, 0, 20, cmolc("2.5"), cmolc("1.2"), cmolc("0.3"), null,
                        cmolc("0.4"), new ExtractedValue(new BigDecimal("52"), ReportedUnit.MG_DM3), null,
                        null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)), null, null));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getPotentialAcidity()).isNull();
        assertThat(camada.getReadings()).doesNotContainKey(EditableLayerField.POTENTIAL_ACIDITY);
    }

    /* Camada recém-lida nunca foi revisada: sem campos editados (nulo, como no banco), não "{}". */
    @Test
    void execute_camadaNovaNaoTemCamposEditados() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getEditedFields()).isNull();
        assertThat(camada.getOriginalReadings()).isNull();
    }

    /*
     * EXT-07, laudo da UNISC: P por Mehlich-1, K por NH4Cl (fora da lista: OTHER), MO em %,
     * micronutrientes em mg/dm3; areia e silte em g/kg viram %. O extrator não dito vira
     * UNKNOWN só quando há teor — sem P, não há método a gravar.
     */
    @Test
    void execute_gravaOsCamposDaEXT07() {
        given(extractionPort.extract(any(), any())).willReturn(new ExtractedSoilReport("UNISC", null, null,
                List.of(new ExtractedLayer("122913/19", null, null, cmolc("11.8"), cmolc("4.7"),
                        new ExtractedValue(new BigDecimal("236"), ReportedUnit.MG_DM3), null, cmolc("0.1"),
                        cmolc("6.0"), new ExtractedClay(new BigDecimal("52"), ClayReportedUnit.PERCENT),
                        new BigDecimal("5.4"), new BigDecimal("5.7"), new BigDecimal("4.5"), new BigDecimal("7.8"),
                        null, null, null, null, NutrientExtractor.MEHLICH_1, NutrientExtractor.OTHER,
                        OrganicMatterUnit.PERCENT, new BigDecimal("4.9"), new BigDecimal("18.8"),
                        new BigDecimal("0.68"), new BigDecimal("3.6"), null, new BigDecimal("30"),
                        new BigDecimal("5.3"), new ExtractedClay(new BigDecimal("280"), ClayReportedUnit.G_KG),
                        new ExtractedClay(new BigDecimal("200"), ClayReportedUnit.G_KG), null, null),
                        new ExtractedLayer("122914/19", null, null, cmolc("15.0"), cmolc("3.6"), cmolc("1.0"),
                                null, cmolc("0.1"), cmolc("6.4"), null, null, null, null, null, null, null, null,
                                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)), null, null));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getPhosphorusMethod()).isEqualTo(NutrientExtractor.MEHLICH_1);
        assertThat(camada.getPotassiumMethod()).isEqualTo(NutrientExtractor.OTHER);
        assertThat(camada.getOrganicMatter()).isEqualByComparingTo("4.5");
        assertThat(camada.getOrganicMatterUnit()).isEqualTo(OrganicMatterUnit.PERCENT);
        assertThat(camada.getPhCacl2()).isEqualByComparingTo("4.9");
        assertThat(camada.getSulfur()).isEqualByComparingTo("18.8");
        assertThat(camada.getBoron()).isEqualByComparingTo("0.68");
        assertThat(camada.getIron()).isNull();
        assertThat(camada.getZinc()).isEqualByComparingTo("5.3");
        assertThat(camada.getSandPercent()).isEqualByComparingTo("28");
        assertThat(camada.getSiltPercent()).isEqualByComparingTo("20");
        // 52 + 28 + 20 = 100 %: a textura confere.
        assertThat(camada.getOutOfRangeValues()).isEmpty();

        SoilAnalysisLayer semP = camadasGravadas().get(1);
        assertThat(semP.getPhosphorusMethod()).isNull();
        assertThat(semP.getPotassiumMethod()).isEqualTo(NutrientExtractor.UNKNOWN);
    }

    @Test
    void execute_clayInGKg_gravaEmPercent() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        assertThat(camadasGravadas().get(0).getClayPercent())
                .isEqualByComparingTo(new BigDecimal("35.0"));
    }

    @Test
    void execute_declaredIndicesMatch_marcaConsistencyOk() {
        // Ca 2,5 + Mg 1,2 + K 0,3 = SB 4,0 · T = 4,0 + 6,0 = 10,0 · V% = 40
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"),
                new BigDecimal("4.0"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L, "agronomo-1");

        assertThat(camadasGravadas().get(0).getConsistencyStatus()).isEqualTo(ConsistencyStatus.OK);
    }

    /**
     * Caso do laudo real: o laboratório imprime V% arredondado. Ca 1,87 + Mg 0,63
     * + K 0,17 = SB 2,67 e T 7,40 dão V = 36,081%, mas o laudo declara 36,1.
     * Comparar arredondado contra arredondado zerava isso e fazia a métrica
     * mentir — ela tem de registrar a diferença real, ainda que dentro da
     * tolerância.
     */
    @Test
    void execute_declaredIndicesRounded_registraDivergenciaPequenaMasNaoZero() {
        given(extractionPort.extract(any(), any())).willReturn(new ExtractedSoilReport(
                "Lab Y", "2026-08-11", "44291",
                List.of(new ExtractedLayer(null, 0, 20,
                        cmolc("1.87"), cmolc("0.63"), cmolc("0.17"), null,
                        cmolc("0.52"), cmolc("4.73"),
                        new ExtractedClay(new BigDecimal("28.4"), ClayReportedUnit.PERCENT),
                        new BigDecimal("4.8"), null, null, null,
                        new BigDecimal("2.67"), new BigDecimal("7.40"),
                        new BigDecimal("36.1"), null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)), null, null));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OK);
        assertThat(camada.getMaxDivergencePct()).isGreaterThan(BigDecimal.ZERO);
        assertThat(camada.getMaxDivergencePct()).isLessThan(new BigDecimal("1"));
    }

    @Test
    void execute_declaredIndicesDiverge_marcaConsistencyDivergent() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"),
                new BigDecimal("9.9"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L, "agronomo-1");

        assertThat(camadasGravadas().get(0).getConsistencyStatus())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
    }

    /*
     * Critério do EXT-01: Al lido com o valor da coluna vizinha (H+Al 6,0) e m%
     * impresso 9,1. SB, T e V% não usam o Al e continuam batendo; a camada tem
     * de gravar o detalhe apontando o m% como a coluna suspeita.
     */
    @Test
    void execute_aluminumReadFromNeighbourColumn_gravaDivergenciaSoNoMPercent() {
        given(extractionPort.extract(any(), any())).willReturn(new ExtractedSoilReport(
                "Lab X", "2026-08-01", "P-1",
                List.of(new ExtractedLayer(null, 0, 20,
                        cmolc("2.5"), cmolc("1.2"), cmolc("0.3"), null, cmolc("6.0"), cmolc("6.0"),
                        new ExtractedClay(new BigDecimal("350"), ClayReportedUnit.G_KG),
                        new BigDecimal("5.4"), null, null, null,
                        new BigDecimal("4.0"), new BigDecimal("10.0"), new BigDecimal("40.0"),
                        new BigDecimal("9.1"), null, null, null, null, null, null, null, null, null, null, null, null, null, null)), null, null));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getConsistencyStatus()).isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(camada.getIndexChecks()).hasSize(4);
        assertThat(camada.getIndexChecks())
                .filteredOn(c -> c.status() == ConsistencyStatus.DIVERGENT)
                .extracting(IndexCheck::index)
                .containsExactly(ReconciledIndex.ALUMINUM_SATURATION);
        assertThat(camada.getMaxDivergencePct()).isNotNull();
    }

    /*
     * Critério do EXT-02: K 117 mg/dm3 lido como cmolc. Sem faixa, a camada só
     * saía DIVERGENT (SB e T não batem). Com faixa, o status aponta o valor
     * impossível — que explica a divergência — e grava o campo suspeito.
     */
    @Test
    void execute_potassioForaDaFaixa_marcaOutOfRangeEGravaOCampo() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("117"),
                new BigDecimal("4.0"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OUT_OF_RANGE);
        assertThat(camada.getOutOfRangeValues())
                .extracting(OutOfRangeValue::attribute)
                .containsExactly(PlausibleRange.POTASSIUM);
        assertThat(camada.getIndexChecks()).hasSize(4);
    }

    @Test
    void execute_tudoNaFaixa_gravaListaVaziaEMantemStatusDaReconferencia() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"),
                new BigDecimal("4.0"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L, "agronomo-1");

        SoilAnalysisLayer camada = camadasGravadas().get(0);
        assertThat(camada.getConsistencyStatus()).isEqualTo(ConsistencyStatus.OK);
        assertThat(camada.getOutOfRangeValues()).isEmpty();
    }

    @Test
    void execute_noDeclaredIndices_marcaNotPossible() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        assertThat(camadasGravadas().get(0).getConsistencyStatus())
                .isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
    }

    @Test
    void execute_layerWithoutPotassium_naoLancaEMarcaNotPossible() {
        // SoilSample exige potassium: montar a amostra explodiria e derrubaria a camada.
        given(extractionPort.extract(any(), any())).willReturn(laudo(null,
                new BigDecimal("4.0"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L, "agronomo-1");

        List<SoilAnalysisLayer> camadas = camadasGravadas();
        assertThat(camadas).hasSize(1);
        assertThat(camadas.get(0).getConsistencyStatus()).isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
    }

    @Test
    void execute_success_marcaAnaliseComoExtracted() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> captor = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(writer).replace(eq(1L), anyList(), captor.capture());
        assertThat(captor.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.EXTRACTED);
        assertThat(captor.getValue().getLabName()).isEqualTo("Lab X");
        assertThat(captor.getValue().getRawExtraction()).contains("Lab X");
    }

    @Test
    void execute_extractionThrows_marcaAnaliseComoFailed() {
        given(extractionPort.extract(any(), any())).willThrow(new RuntimeException("modelo fora do ar"));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> captor = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
    }

    /* M2: a falha não grava a cópia lida antes da chamada ao modelo: relê o laudo e troca só o status. */
    @Test
    void execute_extractionThrows_gravaOStatusSobreOLaudoReLido() {
        SoilAnalysis stale = SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k").labName("Antigo")
                .extractionStatus(ExtractionStatus.PENDING).build();
        SoilAnalysis fresh = SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k").labName("Atual")
                .extractionStatus(ExtractionStatus.PENDING).build();
        given(findSoilAnalysisService.execute(1L)).willReturn(stale, fresh);
        given(extractionPort.extract(any(), any())).willThrow(new RuntimeException("modelo fora do ar"));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> captor = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
        assertThat(captor.getValue().getLabName()).isEqualTo("Atual");
    }

    /* M2: uma leitura concorrente que deu certo não é rebaixada por esta falha. */
    @Test
    void execute_extractionThrows_laudoJaExtraidoNaoViraFailed() {
        SoilAnalysis fresh = SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k")
                .extractionStatus(ExtractionStatus.EXTRACTED).build();
        given(findSoilAnalysisService.execute(1L)).willReturn(
                SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k").extractionStatus(ExtractionStatus.PENDING).build(),
                fresh);
        given(extractionPort.extract(any(), any())).willThrow(new RuntimeException("modelo fora do ar"));

        service.execute(1L, "agronomo-1");

        verify(savePort, never()).save(any());
    }

    /* M2: releitura que falha num laudo com camadas válidas devolve o status de quem tem leitura, não FAILED. */
    @Test
    void execute_releituraFalhaComCamadasValidas_voltaAExtraido() {
        SoilAnalysis pending = SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k")
                .extractionStatus(ExtractionStatus.PENDING).build();
        given(findSoilAnalysisService.execute(1L)).willReturn(pending, pending);
        given(layerListPort.listBySoilAnalysisId(1L)).willReturn(List.of(SoilAnalysisLayer.builder().id(5L).build()));
        given(extractionPort.extract(any(), any())).willThrow(new RuntimeException("modelo fora do ar"));

        service.execute(1L, "agronomo-1");

        ArgumentCaptor<SoilAnalysis> captor = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.EXTRACTED);
    }

    /* EXT-10: cada extração conta nas métricas, com o status de cada camada lida. */
    @Test
    void execute_success_registraAsMetricasEConfereOLaboratorio() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        verify(metrics).recordSuccess(eq("Lab X"), any(), eq(List.of(ConsistencyStatus.NOT_POSSIBLE)), any());
        verify(quality).recentDivergence("Lab X", LabDivergenceWindow.SIZE);
    }

    @Test
    void execute_extractionThrows_registraAFalhaSemConferirOLaboratorio() {
        given(extractionPort.extract(any(), any())).willThrow(new RuntimeException("modelo fora do ar"));

        service.execute(1L, "agronomo-1");

        verify(metrics).recordFailure(any(), any());
        verifyNoInteractions(quality);
    }

    /* Métrica e alerta são observação: se falharem, o laudo lido continua gravado. */
    @Test
    void execute_observacaoFalha_naoDerrubaAExtracao() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));
        given(quality.recentDivergence(any(), anyInt())).willThrow(new RuntimeException("banco lento"));
        willThrow(new RuntimeException("registry")).given(metrics)
                .recordSuccess(any(), any(), any(), any());

        service.execute(1L, "agronomo-1");

        verify(writer).replace(eq(1L), anyList(), any());
        verify(savePort, never()).save(any());
    }

    /* INT-02: a leitura gravada dispara o diagnóstico automático, com o dono do laudo. */
    @Test
    void execute_sucesso_publicaOEventoDeLaudoLidoComOUsuario() {
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        verify(eventPublisher).publishEvent(new SoilAnalysisExtractedEvent(1L, "agronomo-1"));
    }

    /* Leitura que falhou não tem camada para diagnosticar. */
    @Test
    void execute_falha_naoPublicaOEvento() {
        given(extractionPort.extract(any(), any())).willThrow(new IllegalStateException("fora do ar"));

        service.execute(1L, "agronomo-1");

        verify(eventPublisher, never()).publishEvent(any());
    }

    /* LGPD: o nome do produtor e da fazenda do talhão vão junto, para a redação cobri-los antes do modelo. */
    @Test
    void execute_passaAoLeitorOsNomesConhecidosDoTalhao() {
        PersonalDataTerms terms = PersonalDataTerms.of(List.of("José Pereira da Silva"), List.of("Fazenda Boa Vista"));
        given(termsLoader.load(9L, "agronomo-1")).willReturn(terms);
        given(extractionPort.extract(any(), any())).willReturn(laudo(cmolc("0.3"), null, null, null));

        service.execute(1L, "agronomo-1");

        verify(extractionPort).extract(any(), eq(terms));
    }

    /* Sem os nomes não há como cobri-los: o laudo não sai para o modelo e a leitura fica FAILED, com reprocessar. */
    @Test
    void execute_falhaAoBuscarOsNomes_naoEnviaOLaudoEMarcaFalha() {
        given(termsLoader.load(9L, "agronomo-1")).willThrow(new IllegalStateException("fachada fora"));
        given(findSoilAnalysisService.execute(1L)).willReturn(SoilAnalysis.builder().id(1L).fieldId(9L).objectKey("k")
                .extractionStatus(ExtractionStatus.PENDING).build());

        service.execute(1L, "agronomo-1");

        verifyNoInteractions(extractionPort);
        ArgumentCaptor<SoilAnalysis> salvo = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(salvo.capture());
        assertThat(salvo.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
    }
}
