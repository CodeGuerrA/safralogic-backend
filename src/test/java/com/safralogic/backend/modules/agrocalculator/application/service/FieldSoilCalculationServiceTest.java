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
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacadeImpl;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

/**
 * Os cálculos do laudo do talhão para o assistente: só leitura, partindo do talhão do dono. As calculadoras são as
 * de verdade; o que se isola é o laudo, o talhão e a fazenda.
 */
@ExtendWith(MockitoExtension.class)
class FieldSoilCalculationServiceTest {

    private static final String USER = "agronomo-1";
    /**
     * O laudo 1 da lista e a camada de 0 a 20 cm, que a interpretação e a adubação pedem (o talhão tem duas). Na
     * calagem e no gesso há uma só camada na profundidade da conta, e ela é usada sem perguntar.
     */
    private static final SoilSelection CHOSEN = new SoilSelection("1", "camada de 0 a 20 cm");

    /** A implementação, porque o serviço lê o laudo por dois papéis: a facade e o leitor de entidades. */
    @Mock private SoilAnalysisModuleFacadeImpl soilAnalysisFacade;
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
        service = new FieldSoilCalculationService(new FieldSoilContextResolver(fieldFinder, farmReader, calculators),
                new SoilReportPicker(soilAnalysisFacade), interpret,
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

    /** O talhão do dono, sem a fazenda: o que a interpretação, a adubação e as recusas de cultura leem. */
    private void ownedField(String crop) {
        when(fieldFinder.findFieldById(1L, USER)).thenReturn(Field.builder().id(1L).farmId(3L)
                .identification("Talhão 1").area(d("120.5")).currentCrop(crop).build());
    }

    /** O talhão com a UF da fazenda: o que a calagem e o gesso leem para saber a região. */
    private void field(String uf, String crop) {
        ownedField(crop);
        when(farmReader.findFarmById(3L, USER)).thenReturn(Farm.builder().id(3L).state(uf).build());
    }

    /** A leitura da camada escolhida, que a interpretação (e a adubação, por ela) refaz pelo dono do laudo. */
    private void surfaceLayerRead() {
        when(farmFacade.findFarmById(3L, USER)).thenReturn(Farm.builder().id(3L).state("GO").build());
        when(soilAnalysisFacade.findLayerOfReport(14L, 11L, USER)).thenReturn(
                new com.safralogic.backend.modules.soilanalysis.application.facade.LayerWithReport(
                        layer(11L, 14L, 0, 0, 20), report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0))));
    }

    private void reports(SoilAnalysis... reports) {
        when(soilAnalysisFacade.listByField(any(), any(Pageable.class), any()))
                .thenReturn(new PageImpl<>(List.of(reports)));
    }

    private void layers(long reportId, SoilAnalysisLayer... layers) {
        when(soilAnalysisFacade.listLayers(reportId, USER)).thenReturn(List.of(layers));
    }

    private void cerradoReport() {
        reports(report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20), layer(12L, 14L, 1, 20, 40));
    }

    /** Calagem e gesso: o talhão com a região e o laudo do Cerrado. */
    private void cerradoSoy() {
        field("GO", "Soja");
        cerradoReport();
    }

    /** Interpretação e adubação: o talhão, o laudo e a camada que a interpretação relê pelo dono. */
    private void cerradoSoyInterpreted() {
        ownedField("Soja");
        cerradoReport();
        surfaceLayerRead();
    }

    @Test
    void calculateLiming_cerradoSoy_usesTheSurfaceLayerAndPrnt100WithTheFieldArea() {
        cerradoSoy();

        FieldLiming liming = service.calculateLiming(1L, null, CHOSEN, USER);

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
    void calculateLiming_methodNotIndicatedForTheRegion_saysWhichOneTheManualIndicatesBeforeReadingTheReport() {
        field("GO", "Soja");

        assertThatThrownBy(() -> service.calculateLiming(1L, AgronomicMethod.LIMING_SMP_INDEX, SoilSelection.NONE,
                USER)).isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("o manual indica");
        org.mockito.Mockito.verifyNoInteractions(soilAnalysisFacade);
    }

    @Test
    void calculateGypsum_cerradoSoy_usesTheSubsurfaceLayerAndFiftyTimesTheClay() {
        cerradoSoy();

        FieldGypsum gypsum = service.calculateGypsum(1L, CHOSEN, USER);

        assertThat(gypsum.source().layerName()).isEqualTo("camada de 20 a 40 cm");
        assertThat(gypsum.dosePerHectareKg()).isEqualByComparingTo("2100");
        assertThat(gypsum.totalKg()).isEqualByComparingTo(d("2100").multiply(d("120.5")));
    }

    @Test
    void calculateGypsum_aluminumSaturationJustAboveTwenty_isIndicatedByTheFullValueNotTheRoundedOne() {
        field("GO", "Soja");
        reports(report(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        SoilAnalysisLayer subsurface = layer(12L, 14L, 1, 20, 40).toBuilder().calcium(d("0.5000"))
                .magnesium(d("0.2000")).potassium(d("0.0996")).aluminum(d("0.2004")).build();
        layers(14L, layer(11L, 14L, 0, 0, 20), subsurface);

        FieldGypsum gypsum = service.calculateGypsum(1L, CHOSEN, USER);

        // SB 0,7996 + Al 0,2004 = t 1,0000; m% = 20,04, acima do corte de 20 da CT 32 (o arredondado, 20,0, não passa)
        assertThat(gypsum.recommendation()).isEqualTo(GypsumRecommendation.RECOMMENDED);
        assertThat(gypsum.inputs()).filteredOn(input -> input.label().startsWith("Saturação por alumínio"))
                .extracting(input -> input.value()).singleElement().satisfies(m -> assertThat(m).isEqualByComparingTo("20.0"));
    }

    @Test
    void interpret_cerradoSoy_returnsTheClassesOfTheLayerWithItsSource() {
        cerradoSoyInterpreted();

        FieldSoilInterpretation interpretation = service.interpret(1L, CHOSEN, USER);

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
        cerradoSoyInterpreted();

        FieldFertilization fertilization = service.recommendFertilization(1L, d("60"), CHOSEN, USER);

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
        ownedField("Soja");

        // 0,1 a 30 t/ha equivale a 1,67 a 500 sc/ha de 60 kg.
        assertThatThrownBy(() -> service.recommendFertilization(1L, d("1000"), CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("entre 2 e 500 sacas por hectare");
        assertThatThrownBy(() -> service.recommendFertilization(1L, d("1"), CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("entre 2 e 500 sacas por hectare");
    }

    @Test
    void recommendFertilization_extremeScaleYield_isRefusedBeforeAnyArithmetic() {
        ownedField("Soja");

        for (String extreme : new String[] {"1E+1000", "1E-1000"}) {
            assertThatThrownBy(() -> service.recommendFertilization(1L, new BigDecimal(extreme), CHOSEN, USER))
                    .isInstanceOf(SoilCalculationUnavailableException.class)
                    .hasMessageContaining("entre 2 e 500 sacas por hectare")
                    .satisfies(error -> assertThat(error.getMessage()).hasSizeLessThan(300));
        }
    }

    @Test
    void recommendFertilization_withoutTheExpectedYield_asksForIt() {
        ownedField("Soja");

        assertThatThrownBy(() -> service.recommendFertilization(1L, null, CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("produtividade esperada");
    }

    @Test
    void recommendFertilizationInTons_threePointSix_givesTheSameDoseAsSixtyBags() {
        cerradoSoyInterpreted();

        FieldFertilization inTons = service.recommendFertilizationInTons(1L, d("3.6"), CHOSEN, USER);
        FieldFertilization inBags = service.recommendFertilization(1L, d("60"), CHOSEN, USER);

        assertThat(inTons.doses()).isEqualTo(inBags.doses());
        assertThat(inTons.assumptions()).anySatisfy(text -> assertThat(text).contains("60 sc/ha").contains("3,6 t/ha"));
    }

    @Test
    void recommendFertilizationInTons_outOfTheRange_saysTheRangeInTonsBeforeAnyCalculation() {
        ownedField("Soja");

        assertThatThrownBy(() -> service.recommendFertilizationInTons(1L, d("0.1"), CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("entre 0,12 e 30 toneladas por hectare");
        assertThatThrownBy(() -> service.recommendFertilizationInTons(1L, d("31"), CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("entre 0,12 e 30 toneladas por hectare");
        assertThatThrownBy(() -> service.recommendFertilizationInTons(1L, new BigDecimal("1E+1000"), CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .satisfies(error -> assertThat(error.getMessage()).hasSizeLessThan(300));
    }

    @Test
    void recommendFertilizationInTons_withoutTheYield_asksForIt() {
        ownedField("Soja");

        assertThatThrownBy(() -> service.recommendFertilizationInTons(1L, null, CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("produtividade esperada");
    }

    @Test
    void recommendFertilizationInTons_limitsOfTheRange_areAccepted() {
        cerradoSoyInterpreted();

        assertThat(service.recommendFertilizationInTons(1L, d("0.12"), CHOSEN, USER).doses()).isNotNull();
        assertThat(service.recommendFertilizationInTons(1L, d("30"), CHOSEN, USER).doses()).isNotNull();
    }

    @Test
    void calculateLiming_fieldWithoutCrop_saysToFillTheCropInTheFieldForm() {
        ownedField(" ");

        assertThatThrownBy(() -> service.calculateLiming(1L, null, CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("não tem cultura informada")
                .hasMessageContaining("ficha do talhão");
    }

    @Test
    void calculateLiming_pickerRefusal_reachesTheCallerWithItsMessage() {
        field("GO", "Soja");
        reports();

        assertThatThrownBy(() -> service.calculateLiming(1L, null, CHOSEN, USER))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("ainda não tem laudo de solo lido");
    }

    @Test
    void calculateLiming_fieldOfAnotherPerson_failsTheOwnerCheckAndReadsNothing() {
        when(fieldFinder.findFieldById(1L, "intruso")).thenThrow(new IllegalArgumentException("não encontrado"));

        assertThatThrownBy(() -> service.calculateLiming(1L, null, CHOSEN, "intruso"))
                .isInstanceOf(IllegalArgumentException.class);

        verify(fieldFinder).findFieldById(1L, "intruso");
        org.mockito.Mockito.verifyNoInteractions(soilAnalysisFacade);
    }

    @Test
    void calculateLiming_noReportChosen_asksTheReportBeforeAnyCalculation() {
        cerradoSoy();

        assertThatThrownBy(() -> service.calculateLiming(1L, null, SoilSelection.NONE, USER))
                .isInstanceOfSatisfying(SoilChoiceRequiredException.class, choice -> {
                    assertThat(choice.phase()).isEqualTo(SoilChoicePhase.REPORT);
                    assertThat(choice.options()).containsExactly(new SoilChoiceOption("laudo.pdf", "Lido em 01/10/2026, 08h00"));
                });
    }

    @Test
    void calculateLiming_minasGeraisWithoutMethod_asksTheMethodWithTheRegionDefaultFirst() {
        field("MG", "Soja");
        cerradoReport();

        assertThatThrownBy(() -> service.calculateLiming(1L, null, CHOSEN, USER))
                .isInstanceOfSatisfying(SoilChoiceRequiredException.class, choice -> {
                    assertThat(choice.phase()).isEqualTo(SoilChoicePhase.METHOD);
                    assertThat(choice.question()).contains("Talhão 1");
                    assertThat(choice.options()).containsExactly(
                            new SoilChoiceOption("Saturação por bases", "Padrão da região"),
                            new SoilChoiceOption("Neutralização do Al e elevação de Ca+Mg", null));
                });
    }

    @Test
    void calculateLiming_minasGeraisWithTheMethodNumberTyped_calculatesByTheOptionInThatPlace() {
        field("MG", "Soja");
        cerradoReport();

        // "2" é o que a tela desenha ao lado de "Neutralização do Al e elevação de Ca+Mg".
        FieldLiming liming = service.calculateLiming(1L, null, new SoilSelection("1", "camada de 0 a 20 cm", "2"),
                USER);

        assertThat(liming.method()).isEqualTo(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM);
    }

    @Test
    void calculateLiming_minasGeraisWithAMethodNumberOutOfTheList_asksTheMethodAgain() {
        field("MG", "Soja");
        cerradoReport();

        assertThatThrownBy(() -> service.calculateLiming(1L, null,
                new SoilSelection("1", "camada de 0 a 20 cm", "7"), USER))
                .isInstanceOfSatisfying(SoilChoiceRequiredException.class,
                        choice -> assertThat(choice.phase()).isEqualTo(SoilChoicePhase.METHOD));
    }

    @Test
    void calculateLiming_minasGeraisWithTheMethodChosen_calculatesByThatMethod() {
        field("MG", "Soja");
        cerradoReport();

        FieldLiming liming = service.calculateLiming(1L, AgronomicMethod.LIMING_BASE_SATURATION, CHOSEN, USER);

        assertThat(liming.method()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
    }
}
