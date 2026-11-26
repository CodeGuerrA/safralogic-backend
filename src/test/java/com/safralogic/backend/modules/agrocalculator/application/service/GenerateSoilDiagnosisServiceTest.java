package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilDiagnosis;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

/**
 * Diagnóstico do talhão a partir do laudo lido (INT-02), automático ou pelo botão. Decisões
 * do Carlos (30/09): calagem como NC a PRNT 100% (o PRNT nunca é inventado), alvo e ciclo
 * pela cultura do talhão (CALC-09), camada NOT_POSSIBLE gera marcada "não conferida",
 * DIVERGENT e OUT_OF_RANGE viram pendência, e laudo com várias amostras sem profundidade
 * espera a EXT-09 (cada amostra pode ser de um talhão).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GenerateSoilDiagnosisServiceTest {

    private static final String USER = "agronomo-1";

    @Mock private SoilAnalysisModuleFacade soilAnalysisFacade;
    @Mock private OwnedFieldFinder fieldFinder;
    @Mock private FarmModuleFacade farmFacade;
    @Mock private SaveSoilCalculationService saveService;
    @Mock private SoilCalculationDeletePort deletePort;

    private GenerateSoilDiagnosisService service;

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /* O laudo real do Cerrado (AGROLAB): 0-20 e 20-40 cm, teores em cmolc/dm3, argila em %. */
    private static SoilAnalysisLayer camada(long id, int row, Integer de, Integer ate, ConsistencyStatus status) {
        return SoilAnalysisLayer.builder().id(id).soilAnalysisId(14L).rowIndex(row).depthFromCm(de).depthToCm(ate)
                .calcium(d("1.95")).magnesium(d("0.74")).potassium(d("0.2404")).aluminum(d("0.31"))
                .potentialAcidity(d("5.8")).clayPercent(d("42")).consistencyStatus(status).build();
    }

    private void talhao(String uf, String cultura, List<SoilAnalysisLayer> camadas) {
        when(soilAnalysisFacade.findById(14L, USER)).thenReturn(SoilAnalysis.builder().id(14L).fieldId(1L)
                .fileName("laudo.pdf").labName("AGROLAB").build());
        when(soilAnalysisFacade.listLayers(14L, USER)).thenReturn(camadas);
        when(fieldFinder.findFieldById(1L, USER)).thenReturn(Field.builder().id(1L).farmId(3L)
                .area(d("120.5")).currentCrop(cultura).build());
        when(farmFacade.findFarmById(3L, USER)).thenReturn(Farm.builder().id(3L).state(uf).build());
        when(saveService.saveFertilityIndices(any(), any(), any(), any())).thenReturn(salvo(1L));
        when(saveService.saveCationBalance(any(), any(), any(), any())).thenReturn(salvo(2L));
        when(saveService.saveLiming(any(), any(), any(), any())).thenReturn(salvo(3L));
        when(saveService.saveSmpLiming(any(), any(), any(), any())).thenReturn(salvo(4L));
        when(saveService.saveGypsum(any(), any(), any(), any())).thenReturn(salvo(5L));
        when(saveService.saveBoletim100Gypsum(any(), any(), any(), any())).thenReturn(salvo(6L));
    }

    private static SoilCalculation salvo(Long id) {
        return SoilCalculation.builder().id(id).build();
    }

    @BeforeEach
    void setUp() {
        service = new GenerateSoilDiagnosisService(soilAnalysisFacade, fieldFinder, farmFacade, saveService,
                deletePort, new CropDefaultsResolver());
    }

    @Test
    void generate_aluminumSaturationJustAboveTwenty_sendsTheFullValueToTheGypsumCriterion() {
        SoilAnalysisLayer subsuperficie = camada(12L, 1, 20, 40, ConsistencyStatus.OK).toBuilder()
                .calcium(d("0.5000")).magnesium(d("0.2000")).potassium(d("0.0996")).aluminum(d("0.2004")).build();
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK), subsuperficie));

        service.generate(14L, USER);

        ArgumentCaptor<GypsumRequirementDomainRequest> gesso =
                ArgumentCaptor.forClass(GypsumRequirementDomainRequest.class);
        verify(saveService).saveGypsum(eq(1L), gesso.capture(), eq(CalculationOrigin.automatic(12L)), eq(USER));
        // t = 1,0000: m% = 20,04. Arredondado a 1 casa seria 20,0 e perderia o corte "> 20" da CT 32.
        assertThat(gesso.getValue().subsurfaceAluminumSaturation()).isGreaterThan(d("20"));
    }

    @Test
    void cerrado_soja_geraIndicesBalancoCalagemEGesso_depoisDeTrocarOsAutomaticos() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK),
                camada(12L, 1, 20, 40, ConsistencyStatus.OK)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        InOrder ordem = inOrder(deletePort, saveService);
        ordem.verify(deletePort).deleteGeneratedAutomatically(14L);
        ordem.verify(saveService).saveFertilityIndices(eq(1L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER));
        verify(saveService).saveFertilityIndices(eq(1L), any(), eq(CalculationOrigin.automatic(12L)), eq(USER));
        verify(saveService).saveCationBalance(eq(1L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER));

        // Calagem na 0-20 cm: V2 50% da soja no Cerrado (CT 33), NC a PRNT 100%, área do talhão.
        ArgumentCaptor<LimingRequirementDomainRequest> calagem =
                ArgumentCaptor.forClass(LimingRequirementDomainRequest.class);
        verify(saveService).saveLiming(eq(1L), calagem.capture(), eq(CalculationOrigin.automatic(11L)), eq(USER));
        assertThat(calagem.getValue().targetBaseSaturation()).isEqualByComparingTo("50");
        assertThat(calagem.getValue().limestonePrnt()).isEqualByComparingTo("100");
        assertThat(calagem.getValue().areaHectares()).isEqualByComparingTo("120.5");
        assertThat(calagem.getValue().sample()).isEqualTo(new SoilSample(d("1.95"), d("0.74"), d("0.2404"), null,
                d("0.31"), d("5.8"), CationUnit.CMOLC_DM3));

        // Gesso com a 20-40 cm: CT 32 (Cerrado), soja anual, argila e Ca da subsuperfície.
        ArgumentCaptor<GypsumRequirementDomainRequest> gesso =
                ArgumentCaptor.forClass(GypsumRequirementDomainRequest.class);
        verify(saveService).saveGypsum(eq(1L), gesso.capture(), eq(CalculationOrigin.automatic(12L)), eq(USER));
        assertThat(gesso.getValue().cropCycleType()).isEqualTo(CropCycleType.ANNUAL);
        assertThat(gesso.getValue().clayContent()).isEqualByComparingTo("42");
        assertThat(gesso.getValue().subsurfaceCalcium()).isEqualByComparingTo("1.95");
        // m% da 20-40: 100 × 0,31 / (1,95 + 0,74 + 0,2404 + 0,31) = 9,5978, enviado pleno (9,6 só na exibição).
        assertThat(gesso.getValue().subsurfaceAluminumSaturation())
                .isCloseTo(d("9.6"), org.assertj.core.data.Offset.offset(d("0.05")));

        assertThat(diagnosis.generated()).extracting(SoilDiagnosis.Generated::method).containsExactly(
                AgronomicMethod.SOIL_FERTILITY_INDICES, AgronomicMethod.CATION_BALANCE,
                AgronomicMethod.LIMING_BASE_SATURATION,
                AgronomicMethod.SOIL_FERTILITY_INDICES, AgronomicMethod.CATION_BALANCE,
                AgronomicMethod.GYPSUM_CLAY_CONTENT);
        assertThat(diagnosis.pending()).isEmpty();
    }

    @Test
    void camadaDivergente_viraPendencia_eNaoGeraNada() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.DIVERGENT)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService, never()).saveFertilityIndices(any(), any(), any(), any());
        verify(saveService, never()).saveLiming(any(), any(), any(), any());
        assertThat(diagnosis.pending()).singleElement().asString()
                .contains("camada de 0 a 20 cm").contains("revise");
    }

    /* NOT_POSSIBLE gera (a origem grava "não conferida"); sem índice impresso não há o que bater. */
    @Test
    void camadaNaoConferida_gera() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.NOT_POSSIBLE)));

        service.generate(14L, USER);

        verify(saveService).saveLiming(eq(1L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER));
    }

    /* Sem camada de 0-20 cm (ex.: laudo de 0-10 cm) não há calagem: a pendência diz o que informar. */
    @Test
    void semCamadaDe0a20_calagemEGessoViramPendenciaPedindoAProfundidade() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 10, ConsistencyStatus.OK)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService, never()).saveLiming(any(), any(), any(), any());
        verify(saveService, never()).saveGypsum(any(), any(), any(), any());
        assertThat(diagnosis.pending()).hasSize(2);
        assertThat(diagnosis.pending().get(0)).contains("Calagem").contains("0 a 20 cm").contains("profundidade");
        assertThat(diagnosis.pending().get(1)).contains("Gesso").contains("20 a 40 cm").contains("profundidade");
    }

    /* Só a 0-20: a calagem sai e o gesso explica por que não saiu. */
    @Test
    void semCamadaDe20a40_soOGessoViraPendencia() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService).saveLiming(eq(1L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER));
        assertThat(diagnosis.pending()).singleElement().asString().contains("Gesso").contains("profundidade");
    }

    /* EXT-09: amostra sem ligação não vai para talhão nenhum; vira pendência, uma por amostra. */
    @Test
    void variasAmostrasSemLigacao_viramPendencia() {
        talhao("RS", "Soja", List.of(camada(11L, 0, null, null, ConsistencyStatus.OK),
                camada(12L, 1, null, null, ConsistencyStatus.OK)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(deletePort).deleteGeneratedAutomatically(14L);
        verify(saveService, never()).saveFertilityIndices(any(), any(), any(), any());
        assertThat(diagnosis.generated()).isEmpty();
        assertThat(diagnosis.pending()).hasSize(2)
                .allSatisfy(p -> assertThat(p).contains("não está ligada a um talhão"));
    }

    /* A amostra ligada vai para o talhão dela; a profundidade informada na ligação libera a calagem. */
    @Test
    void amostraLigada_geraNoTalhaoDela() {
        SoilAnalysisLayer ligada = camada(11L, 0, 0, 20, ConsistencyStatus.OK).toBuilder().sampleLabel("122913/19")
                .fieldId(2L).depthFromLink(true).smpIndex(d("5.7")).build();
        talhao("RS", "Soja", List.of(ligada, camada(12L, 1, null, null, ConsistencyStatus.OK)));
        when(fieldFinder.findFieldById(2L, USER)).thenReturn(Field.builder().id(2L).farmId(3L)
                .area(d("30")).currentCrop("Soja").build());

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService).saveFertilityIndices(eq(2L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER));
        verify(saveService).saveSmpLiming(eq(2L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER));
        verify(saveService, never()).saveFertilityIndices(eq(1L), any(), any(), any());
        assertThat(diagnosis.pending()).singleElement().asString().contains("não está ligada");
        assertThat(diagnosis.generated()).first().extracting(SoilDiagnosis.Generated::layer)
                .isEqualTo("amostra 122913/19, camada de 0 a 20 cm");
    }

    /* Sem cultura reconhecida não há alvo: índices e balanço saem, a calagem vira pendência. */
    @Test
    void culturaDesconhecida_calagemEGessoViramPendencia() {
        talhao("GO", "Quinoa", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK),
                camada(12L, 1, 20, 40, ConsistencyStatus.OK)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService, never()).saveLiming(any(), any(), any(), any());
        verify(saveService, never()).saveGypsum(any(), any(), any(), any());
        assertThat(diagnosis.pending()).anySatisfy(p -> assertThat(p).startsWith("Calagem:").contains("Quinoa"));
        assertThat(diagnosis.pending()).anySatisfy(p -> assertThat(p).startsWith("Gesso:"));
    }

    /* RS/SC: SMP com o pH da Tabela 5.1; o laudo do Sul traz o índice SMP. */
    @Test
    void sul_calagemPeloSmp_comOPhDaCultura() {
        SoilAnalysisLayer camada = camada(11L, 0, 0, 20, ConsistencyStatus.OK).toBuilder().smpIndex(d("5.7")).build();
        talhao("RS", "Soja", List.of(camada));

        service.generate(14L, USER);

        ArgumentCaptor<SmpLimingDomainRequest> smp = ArgumentCaptor.forClass(SmpLimingDomainRequest.class);
        verify(saveService).saveSmpLiming(eq(1L), smp.capture(), eq(CalculationOrigin.automatic(11L)), eq(USER));
        assertThat(smp.getValue().targetPh()).isEqualTo(TargetPh.PH_6_0);
        assertThat(smp.getValue().limestonePrnt()).isEqualByComparingTo("100");
        verify(saveService, never()).saveLiming(any(), any(), any(), any());
    }

    /* SP: gesso pelo Boletim 100, com a cultura do Boletim para o limite de m%. */
    @Test
    void saoPaulo_gessoPeloBoletim100() {
        talhao("SP", "Café", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK),
                camada(12L, 1, 20, 40, ConsistencyStatus.OK)));

        service.generate(14L, USER);

        ArgumentCaptor<Boletim100GypsumDomainRequest> gesso =
                ArgumentCaptor.forClass(Boletim100GypsumDomainRequest.class);
        verify(saveService).saveBoletim100Gypsum(eq(1L), gesso.capture(), eq(CalculationOrigin.automatic(12L)),
                eq(USER));
        assertThat(gesso.getValue().crop()).isEqualTo(Boletim100GypsumCrop.COFFEE);
    }

    /* Camada 0-20 sem SMP no Sul: não há como tabelar; pendência, sem inventar índice. */
    @Test
    void sul_semSmp_calagemViraPendencia() {
        talhao("RS", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK)));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService, never()).saveSmpLiming(any(), any(), any(), any());
        assertThat(diagnosis.pending()).anySatisfy(p -> assertThat(p).startsWith("Calagem:").contains("SMP"));
    }

    /* Uma calculadora que recusa os teores de uma camada (ex.: CTC zero) não derruba o diagnóstico das outras. */
    @Test
    void calculatorRefusingOneLayer_becomesPending_andTheOtherLayerStillGenerates() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK),
                camada(12L, 1, 20, 40, ConsistencyStatus.OK)));
        when(saveService.saveCationBalance(eq(1L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER)))
                .thenThrow(new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                        "CTC igual a zero"));

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        verify(saveService).saveFertilityIndices(eq(1L), any(), eq(CalculationOrigin.automatic(12L)), eq(USER));
        verify(saveService).saveCationBalance(eq(1L), any(), eq(CalculationOrigin.automatic(12L)), eq(USER));
        assertThat(diagnosis.pending()).anySatisfy(p -> assertThat(p).contains("0 a 20").contains("CTC igual a zero"));
        assertThat(diagnosis.generated()).isNotEmpty();
    }

    /* Falha ao gravar não é recusa de camada: sobe e desfaz o diagnóstico inteiro, sem virar pendência. */
    @Test
    void saveFailure_isNotTreatedAsLayerRefusal() {
        talhao("GO", "Soja", List.of(camada(11L, 0, 0, 20, ConsistencyStatus.OK),
                camada(12L, 1, 20, 40, ConsistencyStatus.OK)));
        when(saveService.saveCationBalance(eq(1L), any(), eq(CalculationOrigin.automatic(11L)), eq(USER)))
                .thenThrow(new AgroCalculationBusinessException(
                        AgroCalculationErrorCode.SOIL_CALCULATION_SAVE_FAILED, "Erro ao salvar cálculo agronômico"));

        assertThatThrownBy(() -> service.generate(14L, USER))
                .isInstanceOf(AgroCalculationBusinessException.class);

        verify(saveService, never()).saveFertilityIndices(eq(1L), any(), eq(CalculationOrigin.automatic(12L)),
                eq(USER));
    }
}
