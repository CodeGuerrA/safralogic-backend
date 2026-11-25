package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.facade.AgroCalculatorModuleFacadeImpl;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldGypsum;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldSoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.FertilizationRecommender;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilInterpretationService;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

/**
 * Os cálculos do laudo do talhão para o assistente: só leitura, partindo do talhão do dono. As calculadoras são as
 * de verdade; o que se isola é o laudo, o talhão e a fazenda.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FieldSoilCalculationServiceTest {

    private static final String USER = "agronomo-1";

    @Mock private SoilAnalysisModuleFacade soilAnalysisFacade;
    @Mock private OwnedFieldFinder fieldFinder;
    @Mock private FarmModuleFacade farmFacade;
    @Mock private FarmReader farmReader;

    private FieldSoilCalculationService service;

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @BeforeEach
    void setUp() {
        SoilFertilityIndicesCalculator indices = new SoilFertilityIndicesCalculator();
        InterpretSoilLayerService interpret = new InterpretSoilLayerService(soilAnalysisFacade, fieldFinder,
                farmFacade, new SoilInterpretationService(indices));
        AgroCalculatorModuleFacadeImpl calculators = new AgroCalculatorModuleFacadeImpl(indices,
                new CationBalanceCalculator(), new SmpLimingCalculator(), new LimingRequirementCalculator(),
                new GypsumRequirementCalculator(), new Boletim100GypsumCalculator(),
                new AluminumCalciumMagnesiumLimingCalculator(), new CropDefaultsResolver());
        service = new FieldSoilCalculationService(soilAnalysisFacade, fieldFinder, farmReader, interpret,
                new RecommendFertilizationService(interpret, new FertilizationRecommender()), calculators);
    }

    /* O laudo real do Cerrado (AGROLAB): 0-20 e 20-40 cm, teores em cmolc/dm3, argila em %. */
    private static SoilAnalysisLayer layer(long id, long reportId, int row, Integer from, Integer to) {
        return SoilAnalysisLayer.builder().id(id).soilAnalysisId(reportId).rowIndex(row).depthFromCm(from)
                .depthToCm(to).calcium(d("1.95")).magnesium(d("0.74")).potassium(d("0.2404")).aluminum(d("0.31"))
                .potentialAcidity(d("5.8")).clayPercent(d("42")).consistencyStatus(ConsistencyStatus.OK).build();
    }

    private static SoilAnalysis report(long id, String file, LocalDateTime createdAt) {
        return SoilAnalysis.builder().id(id).fieldId(1L).fileName(file).createdAt(createdAt)
                .extractionStatus(ExtractionStatus.EXTRACTED).build();
    }

    private void field(String uf, String crop) {
        when(fieldFinder.findFieldById(1L, USER)).thenReturn(Field.builder().id(1L).farmId(3L)
                .identification("Talhão 1").area(d("120.5")).currentCrop(crop).build());
        Farm farm = Farm.builder().id(3L).state(uf).build();
        when(farmFacade.findFarmById(3L, USER)).thenReturn(farm);
        when(farmReader.findFarmById(3L, USER)).thenReturn(farm);
    }

    private void reports(SoilAnalysis... reports) {
        when(soilAnalysisFacade.listByField(any(), any(Pageable.class), any()))
                .thenReturn(new PageImpl<>(List.of(reports)));
    }

    private void layers(long reportId, SoilAnalysisLayer... layers) {
        when(soilAnalysisFacade.listLayers(reportId, USER)).thenReturn(List.of(layers));
    }

    private void cerradoSoy() {
        field("GO", "Soja");
        reports(report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20), layer(12L, 14L, 1, 20, 40));
    }

    @Test
    void calculateLiming_cerradoSoy_usesTheSurfaceLayerAndPrnt100WithTheFieldArea() {
        cerradoSoy();

        FieldLiming liming = service.calculateLiming(1L, null, USER);

        assertThat(liming.method()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
        assertThat(liming.source().layerName()).isEqualTo("camada de 0 a 20 cm");
        assertThat(liming.source().reportName()).isEqualTo("laudo.pdf");
        // NC = T x (V2 - V1) / 100 = 8,73 x (50 - 33,6) / 100 = 1,43 t/ha (PRNT 100); total = 1,43 x 120,5 = 172,32 t.
        assertThat(liming.dosePerHectareTons()).isEqualByComparingTo("1.43");
        assertThat(liming.totalTons()).isEqualByComparingTo("172.32");
        assertThat(liming.totalTons())
                .isCloseTo(liming.dosePerHectareTons().multiply(d("120.5")), org.assertj.core.data.Offset.offset(d("0.01")));
        assertThat(liming.inputs()).extracting(input -> input.label())
                .contains("Saturação por bases atual (V%)", "Saturação por bases desejada (V%)");
    }

    @Test
    void calculateLiming_methodNotIndicatedForTheRegion_saysWhichOneTheManualIndicates() {
        cerradoSoy();

        assertThatThrownBy(() -> service.calculateLiming(1L, AgronomicMethod.LIMING_SMP_INDEX, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("o manual indica");
    }

    @Test
    void calculateGypsum_cerradoSoy_usesTheSubsurfaceLayerAndFiftyTimesTheClay() {
        cerradoSoy();

        FieldGypsum gypsum = service.calculateGypsum(1L, USER);

        assertThat(gypsum.source().layerName()).isEqualTo("camada de 20 a 40 cm");
        assertThat(gypsum.dosePerHectareKg()).isEqualByComparingTo("2100");
        assertThat(gypsum.totalKg()).isEqualByComparingTo(d("2100").multiply(d("120.5")));
    }

    @Test
    void calculateGypsum_withoutTheSubsurfaceLayer_saysWhatIsMissingAndWhereToFixIt() {
        field("GO", "Soja");
        reports(report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThatThrownBy(() -> service.calculateGypsum(1L, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("20 a 40 cm")
                .hasMessageContaining("revisão da análise de solo")
                .hasMessageNotContaining("Id=");
    }

    @Test
    void interpret_cerradoSoy_returnsTheClassesOfTheLayerWithItsSource() {
        cerradoSoy();
        when(soilAnalysisFacade.findLayerOfReport(14L, 11L, USER)).thenReturn(
                new com.safralogic.backend.modules.soilanalysis.application.facade.LayerWithReport(
                        layer(11L, 14L, 0, 0, 20), report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0))));

        FieldSoilInterpretation interpretation = service.interpret(1L, USER);

        // Ca 1,95 cmolc/dm3 (Adequado); K 0,2404 cmolc x 391 = 94 mg/dm3 (Alto), conversão do manual.
        assertThat(interpretation.attributes()).anySatisfy(attribute -> {
            assertThat(attribute.label()).startsWith("Cálcio");
            assertThat(attribute.value()).isEqualByComparingTo("1.95");
            assertThat(attribute.className()).isEqualTo("Adequado");
        });
        assertThat(interpretation.attributes()).anySatisfy(attribute -> {
            assertThat(attribute.label()).startsWith("Potássio");
            assertThat(attribute.value()).isCloseTo(d("94"), org.assertj.core.data.Offset.offset(d("0.1")));
            assertThat(attribute.className()).isEqualTo("Alto");
        });
        assertThat(interpretation.source().layerName()).isEqualTo("camada de 0 a 20 cm");
    }

    @Test
    void recommendFertilization_soy60_returnsDosesOfTheManualWithoutTheModelDoingMath() {
        cerradoSoy();
        when(soilAnalysisFacade.findLayerOfReport(14L, 11L, USER)).thenReturn(
                new com.safralogic.backend.modules.soilanalysis.application.facade.LayerWithReport(
                        layer(11L, 14L, 0, 0, 20), report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0))));

        FieldFertilization fertilization = service.recommendFertilization(1L, d("60"), USER);

        // Manual (Embrapa Cerrados, Tabela 5): K 94 mg/dm3 e classe Alta, então 50% da manutenção de 20 kg de K2O
        // por tonelada de soja. 60 sc/ha de 60 kg = 3,6 t/ha: 20 x 3,6 x 0,5 = 36 kg/ha. Com 60 tratado como t/ha
        // a dose seria 600 kg/ha (16,7 vezes maior).
        FieldFertilization.Dose potassium = fertilization.doses().stream()
                .filter(dose -> dose.nutrient().startsWith("K")).findFirst().orElseThrow();
        assertThat(potassium.minimum()).isEqualByComparingTo("36");
        assertThat(potassium.maximum()).isEqualByComparingTo("36");
        assertThat(fertilization.assumptions()).anySatisfy(text -> assertThat(text)
                .contains("60 sc/ha").contains("3,6 t/ha").contains("saca de 60 kg"));
    }

    @Test
    void recommendFertilization_yieldOutOfTheApiRange_saysWhatToFix() {
        cerradoSoy();

        // 0,1 a 30 t/ha equivale a 1,67 a 500 sc/ha de 60 kg.
        assertThatThrownBy(() -> service.recommendFertilization(1L, d("1000"), USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("entre 2 e 500 sacas por hectare");
        assertThatThrownBy(() -> service.recommendFertilization(1L, d("1"), USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("entre 2 e 500 sacas por hectare");
    }

    @Test
    void recommendFertilization_extremeScaleYield_isRefusedBeforeAnyArithmetic() {
        cerradoSoy();

        for (String extreme : new String[] {"1E+1000", "1E-1000"}) {
            assertThatThrownBy(() -> service.recommendFertilization(1L, new BigDecimal(extreme), USER))
                    .isInstanceOf(SoilCalculationUnavailableException.class)
                    .hasMessageContaining("entre 2 e 500 sacas por hectare")
                    .satisfies(error -> assertThat(error.getMessage()).hasSizeLessThan(300));
        }
    }

    @Test
    void recommendFertilization_withoutTheExpectedYield_asksForIt() {
        cerradoSoy();

        assertThatThrownBy(() -> service.recommendFertilization(1L, null, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("produtividade esperada");
    }

    @Test
    void calculateLiming_fieldWithoutCrop_saysToFillTheCropInTheFieldForm() {
        field("GO", " ");

        assertThatThrownBy(() -> service.calculateLiming(1L, null, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("não tem cultura informada")
                .hasMessageContaining("ficha do talhão");
    }

    @Test
    void calculateLiming_fieldWithoutReadReport_saysToSendTheReport() {
        field("GO", "Soja");
        reports();

        assertThatThrownBy(() -> service.calculateLiming(1L, null, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("ainda não tem laudo de solo lido");
    }

    @Test
    void calculateLiming_reportStillNotReadByTheExtraction_isIgnored() {
        field("GO", "Soja");
        reports(SoilAnalysis.builder().id(14L).fieldId(1L).fileName("x.pdf")
                .extractionStatus(ExtractionStatus.PENDING).build());

        assertThatThrownBy(() -> service.calculateLiming(1L, null, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("ainda não tem laudo de solo lido");
    }

    @Test
    void calculateLiming_multiSampleReportWithNoSampleLinkedToTheField_saysToLinkTheSample() {
        field("GO", "Soja");
        reports(report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, null, null), layer(12L, 14L, 1, null, null));

        assertThatThrownBy(() -> service.calculateLiming(1L, null, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("ainda não foram ligadas a um talhão");
    }

    @Test
    void calculateLiming_twoReports_usesTheMostRecentOne() {
        field("GO", "Soja");
        reports(report(13L, "antigo.pdf", LocalDateTime.of(2025, 5, 1, 8, 0)),
                report(14L, "novo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(service.calculateLiming(1L, null, USER).source().reportName()).isEqualTo("novo.pdf");
    }

    @Test
    void calculateLiming_layerOutOfTheReadingRange_asksToReviewTheLayerBeforeCalculating() {
        field("GO", "Soja");
        reports(report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20).toBuilder().consistencyStatus(ConsistencyStatus.OUT_OF_RANGE).build());

        assertThatThrownBy(() -> service.calculateLiming(1L, null, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("Revise a camada");
    }

    @Test
    void calculateLiming_fieldOfAnotherPerson_failsTheOwnerCheckAndReadsNothing() {
        when(fieldFinder.findFieldById(1L, "intruso")).thenThrow(new IllegalArgumentException("não encontrado"));

        assertThatThrownBy(() -> service.calculateLiming(1L, null, "intruso"))
                .isInstanceOf(IllegalArgumentException.class);

        verify(fieldFinder).findFieldById(1L, "intruso");
        org.mockito.Mockito.verifyNoInteractions(soilAnalysisFacade);
    }
}
