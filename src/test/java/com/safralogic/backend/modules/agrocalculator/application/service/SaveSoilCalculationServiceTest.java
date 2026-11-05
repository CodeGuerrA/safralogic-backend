package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationSavePort;
import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.service.FindSoilAnalysisLayerService.LayerWithReport;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

@ExtendWith(MockitoExtension.class)
class SaveSoilCalculationServiceTest {

    @Mock
    private FieldModuleFacade fieldModuleFacade;

    @Mock
    private CycleFindPort cycleFindPort;

    @Mock
    private SoilCalculationSavePort savePort;

    @Mock
    private com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort findPort;

    @Mock
    private SoilAnalysisModuleFacade soilAnalysisModuleFacade;

    @Spy
    private final LimingRequirementCalculator limingCalculator = new LimingRequirementCalculator();

    @Spy
    private final SoilFertilityIndicesCalculator indicesCalculator = new SoilFertilityIndicesCalculator();

    @Spy
    private final GypsumRequirementCalculator gypsumCalculator = new GypsumRequirementCalculator();

    @Spy
    private final CationBalanceCalculator cationBalanceCalculator = new CationBalanceCalculator();

    @Spy
    private final AluminumCalciumMagnesiumLimingCalculator aluminumCalciumMagnesiumCalculator =
            new AluminumCalciumMagnesiumLimingCalculator();

    @Spy
    private final Boletim100GypsumCalculator boletim100GypsumCalculator = new Boletim100GypsumCalculator();

    @Spy
    private final SmpLimingCalculator smpLimingCalculator = new SmpLimingCalculator();

    @InjectMocks
    private SaveSoilCalculationService service;

    /**
     * Manual RS/SC 2016, Tabela 5.2: SMP 6,5 com pH 6,0 → 1,1 t/ha (PRNT 100%), com o aviso de
     * solo pouco tamponado (SMP acima de 6,3); incorporação a 10 cm lembra a regra do plantio direto.
     */
    private static SmpLimingDomainRequest smpRequest() {
        return new SmpLimingDomainRequest(new BigDecimal("6.5"), TargetPh.PH_6_0, new BigDecimal("100"),
                null, LimeApplication.of(new BigDecimal("10"), new BigDecimal("100")));
    }

    @Test
    void saveSmpLiming_fieldOfAnotherUser_lancaFieldNotFoundENaoGrava() {
        when(fieldModuleFacade.findFieldById(7L, "outro-user"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> service.saveSmpLiming(7L, smpRequest(), CalculationOrigin.manual(null), "outro-user"))
                .isInstanceOf(FieldNotFoundException.class);

        verify(savePort, never()).save(any());
    }

    /* O card pede o snapshot com a fita, a aplicação e os dois avisos do SMP. */
    @Test
    void saveSmpLiming_validRequest_gravaAFitaAAplicacaoEOsAvisosCalculadosNoServidor() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveSmpLiming(7L, smpRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();

        assertThat(saved.getMethod()).isEqualTo(AgronomicMethod.LIMING_SMP_INDEX);
        assertThat(saved.getSource()).contains("2016");
        assertThat(saved.getInput().get("smpIndex").toString()).isEqualTo("6.5");
        assertThat(saved.getResult().get("tabulatedDoseTons").toString()).isEqualTo("1.1");
        assertThat(saved.getResult()).containsKeys("application", "steps", "dosePerHectareTons");
        assertThat(saved.getResult().get("lowBufferWarning").toString()).contains("6,3");
        assertThat(saved.getResult().get("noTillWarning")).isNotNull();
        assertThat(saved.getResult()).doesNotContainKey("method");
    }

    /** Café em SP: argila 600 g/kg → 3.600 kg/ha; Ca 3 mmolc/dm3 abaixo de 4 indica. */
    private static Boletim100GypsumDomainRequest boletim100GypsumRequest() {
        return new Boletim100GypsumDomainRequest(new BigDecimal("600"), ClayUnit.G_KG, Boletim100GypsumCrop.COFFEE,
                new BigDecimal("45"), new BigDecimal("3"), CationUnit.MMOLC_DM3, null);
    }

    @Test
    void saveBoletim100Gypsum_fieldOfAnotherUser_lancaFieldNotFoundENaoGrava() {
        when(fieldModuleFacade.findFieldById(7L, "outro-user"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> service.saveBoletim100Gypsum(7L, boletim100GypsumRequest(), CalculationOrigin.manual(null), "outro-user"))
                .isInstanceOf(FieldNotFoundException.class);

        verify(savePort, never()).save(any());
    }

    @Test
    void saveBoletim100Gypsum_validRequest_gravaComOMetodoDoBoletim100EADoseDoServidor() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveBoletim100Gypsum(7L, boletim100GypsumRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();

        assertThat(saved.getMethod()).isEqualTo(AgronomicMethod.GYPSUM_BOLETIM_100);
        assertThat(saved.getSource()).contains("Boletim Técnico, 100");
        assertThat(saved.getInput().get("crop")).isEqualTo("COFFEE");
        assertThat(saved.getResult().get("dosePerHectareKg").toString()).isEqualTo("3600");
        assertThat(saved.getResult().get("recommendation")).isEqualTo("RECOMMENDED");
    }

    private static LimingRequirementDomainRequest limingRequest() {
        return new LimingRequirementDomainRequest(
                new SoilSample(new BigDecimal("2.5"), new BigDecimal("1.2"), new BigDecimal("0.3"),
                        null, new BigDecimal("0.4"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3),
                new BigDecimal("70"), new BigDecimal("100"), null);
    }

    /** Exemplo resolvido do manual (cafeeiro): argila 60%, mt 25, X 3,5, PRNT 100 → NC 4,94 t/ha. */
    private static AluminumCalciumMagnesiumLimingDomainRequest aluminumCalciumMagnesiumRequest() {
        return new AluminumCalciumMagnesiumLimingDomainRequest(
                new SoilSample(new BigDecimal("0.1"), new BigDecimal("0.1"), new BigDecimal("0.01"),
                        null, new BigDecimal("0.8"), new BigDecimal("7.8"), CationUnit.CMOLC_DM3),
                new BigDecimal("60"), null, new BigDecimal("25"), new BigDecimal("3.5"), new BigDecimal("100"),
                null, null, LimingCrop.COFFEE);
    }

    @Test
    void saveAluminumCalciumMagnesiumLiming_fieldOfAnotherUser_lancaFieldNotFoundENaoGrava() {
        when(fieldModuleFacade.findFieldById(7L, "outro-user"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> service.saveAluminumCalciumMagnesiumLiming(
                7L, aluminumCalciumMagnesiumRequest(), CalculationOrigin.manual(null), "outro-user"))
                .isInstanceOf(FieldNotFoundException.class);

        verify(savePort, never()).save(any());
    }

    @Test
    void saveAluminumCalciumMagnesiumLiming_validRequest_gravaComOMetodoDoAlECaMgEOResultadoDoServidor() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.of(Cycle.builder().id(3L).build()));
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveAluminumCalciumMagnesiumLiming(7L, aluminumCalciumMagnesiumRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();

        assertThat(saved.getFieldId()).isEqualTo(7L);
        assertThat(saved.getCycleId()).isEqualTo(3L);
        assertThat(saved.getMethod()).isEqualTo(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM);
        assertThat(saved.getCreatedBy()).isEqualTo("user-1");
        assertThat(saved.getSource()).contains("5ª Aproximação");
        assertThat(saved.getInput()).containsKeys("clayPercent", "maxAluminumSaturation", "crop");
        assertThat(saved.getInput().get("crop")).isEqualTo("COFFEE");
        assertThat(saved.getResult().get("requirementTons").toString()).isEqualTo("4.94");
        assertThat(saved.getResult()).doesNotContainKey("method");
    }

    @Test
    void saveLiming_fieldOfAnotherUser_lancaFieldNotFoundENaoGrava() {
        when(fieldModuleFacade.findFieldById(7L, "outro-user"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(null), "outro-user"))
                .isInstanceOf(FieldNotFoundException.class);

        verify(savePort, never()).save(any());
    }

    @Test
    void saveLiming_validRequest_gravaResultadoCalculadoNoServidor() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.of(Cycle.builder().id(3L).build()));
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();

        assertThat(saved.getFieldId()).isEqualTo(7L);
        assertThat(saved.getCycleId()).isEqualTo(3L);
        assertThat(saved.getMethod()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
        assertThat(saved.getCreatedBy()).isEqualTo("user-1");
        assertThat(saved.getSource()).contains("Circular Técnica, 33");
        assertThat(saved.getInput()).containsKey("targetBaseSaturation");
        assertThat(saved.getResult().get("dosePerHectareTons").toString()).isEqualTo("3.00");
        assertThat(saved.getResult()).doesNotContainKey("method");
    }

    /*
     * O histórico é o registro de auditoria da recomendação: guarda a fita (cada passo
     * com a substituição) e a aplicação só com o que o agrônomo informou — nenhum
     * campo derivado de método do record (matchesReference, fatores) vaza no JSON.
     */
    @Test
    @SuppressWarnings("unchecked")
    void saveLiming_gravaAFitaEAAplicacaoSemCamposDerivados() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        Map<String, Object> result = captor.getValue().getResult();

        assertThat((Map<String, Object>) result.get("application"))
                .containsOnlyKeys("incorporationDepthCm", "coveredSurfacePercent");
        List<Map<String, Object>> steps = (List<Map<String, Object>>) result.get("steps");
        assertThat(steps).isNotEmpty();
        assertThat(steps.get(0)).containsKeys("label", "formula", "substitution", "result", "unit", "reference");
        assertThat(steps).extracting(step -> step.get("label")).contains("Necessidade de calagem (NC)");
    }

    @Test
    void saveCationBalance_validRequest_gravaIndicadoresComFaixaEMotivoNoSnapshot() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SoilSample withoutPotassium = new SoilSample(
                new BigDecimal("0.4"), new BigDecimal("0.1"), BigDecimal.ZERO,
                null, new BigDecimal("1.5"), new BigDecimal("5.2"), CationUnit.CMOLC_DM3);

        service.saveCationBalance(7L, withoutPotassium, CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();

        assertThat(saved.getMethod()).isEqualTo(AgronomicMethod.CATION_BALANCE);
        assertThat(saved.getSource()).contains("ANDA");
        assertThat(saved.getInput().get("potassium").toString()).isEqualTo("0");

        @SuppressWarnings("unchecked")
        Map<String, Object> caMg = (Map<String, Object>) saved.getResult().get("calciumMagnesiumRatio");
        assertThat(caMg.get("value").toString()).isEqualTo("4.0");
        assertThat(caMg.get("interpretation")).isEqualTo("ADEQUATE");
        assertThat(caMg.get("adequateUpperBound").toString()).isEqualTo("10");

        @SuppressWarnings("unchecked")
        Map<String, Object> caK = (Map<String, Object>) saved.getResult().get("calciumPotassiumRatio");
        assertThat(caK.get("value")).isNull();
        assertThat(caK.get("reason").toString()).contains("Potássio igual a zero");
        assertThat(saved.getResult()).doesNotContainKey("method");
    }

    @Test
    void saveLiming_fieldWithoutActiveCycle_gravaComCycleIdNulo() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getCycleId()).isNull();
    }

    /*
     * CALC-11: o PDF sai do snapshot, nunca do enum de hoje. As premissas do método e a
     * origem dos teores (laudo, laboratório e camada) passam a ser gravadas no cálculo.
     */
    @Test
    void saveLiming_comCamadaDoLaudo_gravaAsPremissasEAOrigemDosTeores() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(soilAnalysisModuleFacade.findLayer(30L, "user-1")).thenReturn(new LayerWithReport(
                SoilAnalysisLayer.builder().id(30L).soilAnalysisId(3L).rowIndex(0).depthFromCm(0).depthToCm(20).build(),
                SoilAnalysis.builder().id(3L).fieldId(7L).fileName("laudo-2026.pdf").labName("Laboratório Solo Fértil")
                        .build()));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(30L), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();
        assertThat(saved.getAssumptions()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION.getAssumptions());
        assertThat(saved.getReportOrigin().soilAnalysisId()).isEqualTo(3L);
        assertThat(saved.getReportOrigin().layerId()).isEqualTo(30L);
        assertThat(saved.getReportOrigin().fileName()).isEqualTo("laudo-2026.pdf");
        assertThat(saved.getReportOrigin().labName()).isEqualTo("Laboratório Solo Fértil");
        assertThat(saved.getReportOrigin().description())
                .isEqualTo("laudo-2026.pdf, Laboratório Solo Fértil, camada de 0 a 20 cm");
    }

    /* Sem camada (teores digitados), o cálculo grava as premissas e fica sem origem. */
    @Test
    void saveLiming_semCamada_gravaAsPremissasSemOrigem() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getAssumptions()).isNotEmpty();
        assertThat(captor.getValue().getReportOrigin()).isNull();
        verify(soilAnalysisModuleFacade, never()).findLayer(any(), any());
    }

    /* Camada de laudo de outro talhão não vira origem: seria atribuir o cálculo ao laudo errado. */
    @Test
    void saveLiming_camadaDeOutroTalhao_recusaENaoGrava() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(soilAnalysisModuleFacade.findLayer(30L, "user-1")).thenReturn(new LayerWithReport(
                SoilAnalysisLayer.builder().id(30L).soilAnalysisId(3L).rowIndex(0).build(),
                SoilAnalysis.builder().id(3L).fieldId(8L).fileName("outro.pdf").build()));

        assertThatThrownBy(() -> service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(30L), "user-1"))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .hasMessageContaining("outro talhão");
        verify(savePort, never()).save(any());
    }

    /* INT-02: o diagnóstico grava marcado como automático; o agrônomo, como manual. */
    @Test
    void saveLiming_automatico_ficaMarcado() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.automatic(null), "user-1");
        service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(null), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(SoilCalculation::isGeneratedAutomatically)
                .containsExactly(true, false);
    }

    /* INT-02: camada que o laudo não deixou conferir fica marcada no cálculo, não só na tela. */
    @Test
    void saveLiming_camadaNaoConferida_ficaDitaNaOrigem() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(soilAnalysisModuleFacade.findLayer(30L, "user-1")).thenReturn(new LayerWithReport(
                SoilAnalysisLayer.builder().id(30L).soilAnalysisId(3L).rowIndex(0).depthFromCm(0).depthToCm(20)
                        .consistencyStatus(ConsistencyStatus.NOT_POSSIBLE).build(),
                SoilAnalysis.builder().id(3L).fieldId(7L).fileName("laudo.pdf").labName("Lab X").build()));

        service.saveLiming(7L, limingRequest(), CalculationOrigin.automatic(30L), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getReportOrigin().description()).isEqualTo(
                "laudo.pdf, Lab X, camada de 0 a 20 cm, teores não conferidos pelos índices do laudo");
    }

    /* EXT-09: a amostra ligada a outro talhão da fazenda vale para ele, e só para ele. */
    @Test
    void saveLiming_amostraLigada_valeParaOTalhaoDela() {
        when(fieldModuleFacade.findFieldById(8L, "user-1")).thenReturn(Field.builder().id(8L).build());
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(8L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(soilAnalysisModuleFacade.findLayer(30L, "user-1")).thenReturn(new LayerWithReport(
                SoilAnalysisLayer.builder().id(30L).soilAnalysisId(3L).rowIndex(2).sampleLabel("122915/19")
                        .fieldId(8L).build(),
                SoilAnalysis.builder().id(3L).fieldId(7L).fileName("laudo.pdf").build()));

        service.saveLiming(8L, limingRequest(), CalculationOrigin.manual(30L), "user-1");

        assertThatThrownBy(() -> service.saveLiming(7L, limingRequest(), CalculationOrigin.manual(30L), "user-1"))
                .isInstanceOf(AgroCalculationBusinessException.class);
    }

    // ---- app offline: clientRequestId (Onda 1c) ----

    private final java.util.UUID key = java.util.UUID.fromString("0b9d2c1e-6f64-4a53-8d1b-2a1f3c4d5e6f");

    @Test
    void saveSmpLiming_comChaveJaGravada_devolveOCalculoDaPrimeiraVezSemGravarOutro() {
        var first = com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation.builder()
                .id(55L).fieldId(7L).createdBy("ana").clientRequestId(key).build();
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(java.util.Optional.of(first));

        var result = service.saveSmpLiming(7L, smpRequest(), CalculationOrigin.manual(null, key), "ana");

        assertThat(result).isSameAs(first);
        verify(savePort, never()).save(any());
    }

    @Test
    void saveSmpLiming_comChaveGastaEmOutroTalhao_responde409() {
        var first = com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation.builder()
                .id(55L).fieldId(99L).createdBy("ana").clientRequestId(key).build();
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(java.util.Optional.of(first));

        assertThatThrownBy(() -> service.saveSmpLiming(7L, smpRequest(), CalculationOrigin.manual(null, key), "ana"))
                .isInstanceOf(com.safralogic.backend.shared.sync.ClientRequestConflictException.class);
        verify(savePort, never()).save(any());
    }

    @Test
    void saveSmpLiming_comChaveNova_gravaComAChaveEORecalculoDoServidor() {
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(java.util.Optional.empty());
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var saved = service.saveSmpLiming(7L, smpRequest(), CalculationOrigin.manual(null, key), "ana");

        assertThat(saved.getClientRequestId()).isEqualTo(key);
        assertThat(saved.getCreatedBy()).isEqualTo("ana");
        assertThat(saved.getResult()).isNotEmpty(); // o resultado é sempre o recalculado, nunca o do cliente
    }
}
