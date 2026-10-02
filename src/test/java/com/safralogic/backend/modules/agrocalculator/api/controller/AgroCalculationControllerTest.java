package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.agrocalculator.api.dto.request.GypsumRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.LimeApplicationRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.LimingRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SoilSampleRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.CationBalanceResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.GypsumRequirementResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.LimingRequirementResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.MethodReferenceResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilFertilityIndicesResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilRegionResponse;
import com.safralogic.backend.modules.agrocalculator.application.facade.AgroCalculatorModuleFacade;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AluminumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceRange;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SodiumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalanceIndicator;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;

/**
 * Valida o contrato HTTP: status, delegação para a facade e a presença do
 * manual em toda resposta.
 */
@ExtendWith(MockitoExtension.class)
class AgroCalculationControllerTest {

    @Mock
    private AgroCalculatorModuleFacade facade;

    @InjectMocks
    private AgroCalculationController controller;

    @Test
    void calculateSoilFertilityIndices_validRequest_retornaOkComFonteDoManual() {
        when(facade.calculateFertilityIndices(any())).thenReturn(new SoilFertilityIndices(
                new BigDecimal("4.00"), new BigDecimal("4.40"), new BigDecimal("10.00"),
                new BigDecimal("40.0"), new BigDecimal("9.1"), AluminumSaturationClass.LOW,
                new BigDecimal("6.7"), SodiumSaturationClass.ATTENTION,
                List.of(),
                AgronomicMethod.SOIL_FERTILITY_INDICES));

        SoilSampleRequest request = new SoilSampleRequest(
                new BigDecimal("2.5"), new BigDecimal("1.2"), new BigDecimal("0.3"),
                null, new BigDecimal("0.4"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3);

        ResponseEntity<SoilFertilityIndicesResponse> result =
                controller.calculateSoilFertilityIndices(request);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().baseSaturation()).isEqualByComparingTo("40.0");
        assertThat(result.getBody().aluminumSaturationClass()).isEqualTo("LOW");
        assertThat(result.getBody().sodiumSaturation()).isEqualByComparingTo("6.7");
        assertThat(result.getBody().sodiumSaturationClass()).isEqualTo("ATTENTION");
        assertThat(result.getBody().sodiumSaturationDescription()).contains("Atenção");
        assertThat(result.getBody().method().source()).contains("Manual de Métodos de Análise de Solo");
    }

    @Test
    void calculateCationBalance_validRequest_retornaOkComFaixaEMotivoDoDivisorZero() {
        CationBalanceIndicator caMg = CationBalanceIndicator.of(
                new BigDecimal("4.0"), CationBalanceRange.CALCIUM_MAGNESIUM_RATIO);
        CationBalanceIndicator undefinedByPotassium = CationBalanceIndicator.undefined(
                CationBalanceRange.CALCIUM_POTASSIUM_RATIO, "Potássio igual a zero na amostra: relação Ca/K indefinida.");
        when(facade.calculateCationBalance(any())).thenReturn(new CationBalance(
                caMg, undefinedByPotassium, undefinedByPotassium, undefinedByPotassium,
                CationBalanceIndicator.of(new BigDecimal("7.0"), CationBalanceRange.CALCIUM_SATURATION),
                CationBalanceIndicator.of(new BigDecimal("1.7"), CationBalanceRange.MAGNESIUM_SATURATION),
                CationBalanceIndicator.of(new BigDecimal("0.0"), CationBalanceRange.POTASSIUM_SATURATION),
                CationBalanceIndicator.of(new BigDecimal("0.0"), CationBalanceRange.POTASSIUM_SATURATION_CERRADO),
                List.of(),
                AgronomicMethod.CATION_BALANCE));

        SoilSampleRequest request = new SoilSampleRequest(
                new BigDecimal("0.4"), new BigDecimal("0.1"), BigDecimal.ZERO,
                null, new BigDecimal("1.5"), new BigDecimal("5.2"), CationUnit.CMOLC_DM3);

        ResponseEntity<CationBalanceResponse> result = controller.calculateCationBalance(request);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().calciumMagnesiumRatio().value()).isEqualByComparingTo("4.0");
        assertThat(result.getBody().calciumMagnesiumRatio().interpretation()).isEqualTo("ADEQUATE");
        assertThat(result.getBody().calciumMagnesiumRatio().interpretationDescription())
                .isEqualTo("Dentro da faixa adequada");
        assertThat(result.getBody().calciumMagnesiumRatio().adequateLowerBound()).isEqualByComparingTo("2");
        assertThat(result.getBody().calciumMagnesiumRatio().adequateUpperBound()).isEqualByComparingTo("10");
        assertThat(result.getBody().calciumPotassiumRatio().value()).isNull();
        assertThat(result.getBody().calciumPotassiumRatio().interpretation()).isNull();
        assertThat(result.getBody().calciumPotassiumRatio().reason()).contains("Potássio igual a zero");
        assertThat(result.getBody().method().source()).contains("LOPES").contains("ANDA");
    }

    @Test
    void calculateLimingRequirement_validRequest_retornaOkComDose() {
        when(facade.calculateLimingRequirement(any())).thenReturn(new LimingRequirement(
                new BigDecimal("40.0"), new BigDecimal("70.0"), new BigDecimal("10.00"),
                new BigDecimal("1.18"), new BigDecimal("3.53"),
                LimeApplication.of(new BigDecimal("30"), null), new BigDecimal("5.30"), null, null,
                List.of(new CalculationStep("Necessidade de calagem (NC)", "NC = T × (V2 − V1) / 100 × f",
                        "10 × (70 − 40) / 100 × 1,1765 = 3,53", new BigDecimal("3.53"), "t/ha",
                        "Circular Técnica 33 (Embrapa Cerrados)")),
                AgronomicMethod.LIMING_BASE_SATURATION));

        LimingRequirementRequest request = new LimingRequirementRequest(
                new SoilSampleRequest(new BigDecimal("2.5"), new BigDecimal("1.2"), new BigDecimal("0.3"),
                        null, new BigDecimal("0.4"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3),
                new BigDecimal("70"), new BigDecimal("85"), null,
                new LimeApplicationRequest(new BigDecimal("30"), null), null, null);

        ResponseEntity<LimingRequirementResponse> result = controller.calculateLimingRequirement(request);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().referenceDosePerHectareTons()).isEqualByComparingTo("3.53");
        assertThat(result.getBody().dosePerHectareTons()).isEqualByComparingTo("5.30");
        assertThat(result.getBody().application().depthFactor()).isEqualByComparingTo("1.5");
        assertThat(result.getBody().application().coveredSurfacePercent()).isEqualByComparingTo("100");
        assertThat(result.getBody().steps()).singleElement().satisfies(step -> {
            assertThat(step.substitution()).isEqualTo("10 × (70 − 40) / 100 × 1,1765 = 3,53");
            assertThat(step.reference()).isEqualTo("Circular Técnica 33 (Embrapa Cerrados)");
        });
        assertThat(result.getBody().method().source()).contains("Circular Técnica, 33");
    }

    @Test
    void calculateGypsumRequirement_validRequest_retornaOkComIndicacao() {
        when(facade.calculateGypsumRequirement(any())).thenReturn(new GypsumRequirement(
                new BigDecimal("1750"), null, GypsumRecommendation.RECOMMENDED,
                "Saturação por alumínio de 25% na subsuperfície, acima do limite de 20%.",
                null,
                List.of(),
                AgronomicMethod.GYPSUM_CLAY_CONTENT));

        GypsumRequirementRequest request = new GypsumRequirementRequest(
                new BigDecimal("35"), ClayUnit.PERCENT, CropCycleType.ANNUAL,
                new BigDecimal("25"), null, null, null, null, null);

        ResponseEntity<GypsumRequirementResponse> result = controller.calculateGypsumRequirement(request);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().recommendation()).isEqualTo("RECOMMENDED");
        assertThat(result.getBody().method().source()).contains("Circular Técnica, 32");
    }

    @Test
    void listMethods_semParametro_retornaTodosOsMetodosComFormulaEFonte() {
        ResponseEntity<List<MethodReferenceResponse>> result = controller.listMethods();

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).hasSize(AgronomicMethod.values().length);
        assertThat(result.getBody()).allSatisfy(method -> {
            assertThat(method.formula()).isNotBlank();
            assertThat(method.source()).isNotBlank();
            assertThat(method.assumptions()).isNotEmpty();
        });
    }

    /*
     * A tela sugere a tecla de calagem pelo manual da região; a regra UF → método
     * fica só aqui (SoilRegion), o frontend consulta em vez de copiá-la.
     */
    @Test
    void regionOf_ufConhecida_devolveARegiaoEOMetodoDeCalagem() {
        assertThat(controller.regionOf("go").getBody())
                .isEqualTo(new SoilRegionResponse("CERRADO", "LIMING_BASE_SATURATION", List.of("LIMING_BASE_SATURATION"),
                        "GYPSUM_CLAY_CONTENT"));
        assertThat(controller.regionOf("RS").getBody())
                .isEqualTo(new SoilRegionResponse("SOUTH", "LIMING_SMP_INDEX", List.of("LIMING_SMP_INDEX"), null));
        assertThat(controller.regionOf("SP").getBody())
                .isEqualTo(new SoilRegionResponse("SAO_PAULO", "LIMING_BASE_SATURATION", List.of("LIMING_BASE_SATURATION"),
                        "GYPSUM_BOLETIM_100"));
    }

    @Test
    void regionOf_minasGerais_devolveOsDoisMetodosComOPadraoPrimeiro() {
        assertThat(controller.regionOf("MG").getBody()).isEqualTo(new SoilRegionResponse("MINAS_GERAIS",
                "LIMING_BASE_SATURATION", List.of("LIMING_BASE_SATURATION", "LIMING_ALUMINUM_CALCIUM_MAGNESIUM"),
                "GYPSUM_CLAY_CONTENT"));
    }

    @Test
    void regionOf_ufForaDasListas_regiaoIndefinidaSemMetodo() {
        assertThat(controller.regionOf("AM").getBody()).isEqualTo(new SoilRegionResponse("UNDEFINED", null, List.of(), null));
    }
}
