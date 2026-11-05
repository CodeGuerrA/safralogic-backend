package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import com.safralogic.backend.modules.agrocalculator.api.dto.request.AluminumCalciumMagnesiumLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.Boletim100GypsumRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SmpLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SoilSampleRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilCalculationResponse;
import com.safralogic.backend.modules.agrocalculator.application.service.DeleteSoilCalculationService;
import com.safralogic.backend.modules.agrocalculator.application.service.ListSoilCalculationsService;
import com.safralogic.backend.modules.agrocalculator.application.service.SaveSoilCalculationService;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;

/**
 * Contrato HTTP do histórico: 201, delegação ao service com o subject do JWT
 * e o snapshot gravado de volta na resposta.
 */
@ExtendWith(MockitoExtension.class)
class SoilCalculationHistoryControllerTest {

    @Mock
    private SaveSoilCalculationService saveService;

    @Mock
    private ListSoilCalculationsService listService;

    @Mock
    private DeleteSoilCalculationService deleteService;

    @InjectMocks
    private SoilCalculationHistoryController controller;

    @Test
    void saveCationBalance_validRequest_retorna201ComSnapshotDoTalhao() {
        SoilCalculation saved = SoilCalculation.of(
                7L, 3L, AgronomicMethod.CATION_BALANCE,
                Map.of("calcium", new BigDecimal("0.4")),
                Map.of("calciumMagnesiumRatio", Map.of("value", new BigDecimal("4.0"))),
                null, "user-1").toBuilder().id(42L).build();
        when(saveService.saveCationBalance(eq(7L), any(), eq(CalculationOrigin.manual(null)), eq("user-1"))).thenReturn(saved);

        SoilSampleRequest request = new SoilSampleRequest(
                new BigDecimal("0.4"), new BigDecimal("0.1"), new BigDecimal("0.05"),
                null, new BigDecimal("1.5"), new BigDecimal("5.2"), CationUnit.CMOLC_DM3);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user-1").build();

        ResponseEntity<SoilCalculationResponse> result = controller.saveCationBalance(7L, request, null, null, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().id()).isEqualTo(42L);
        assertThat(result.getBody().method()).isEqualTo("CATION_BALANCE");
        assertThat(result.getBody().source()).contains("ANDA");
        assertThat(result.getBody().result()).containsKey("calciumMagnesiumRatio");
    }

    @Test
    void saveAluminumCalciumMagnesiumLiming_validRequest_retorna201EDelegaAoServiceComOSubjectDoJwt() {
        SoilCalculation saved = SoilCalculation.of(
                7L, null, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM,
                Map.of("clayContent", new BigDecimal("60")),
                Map.of("requirementTons", new BigDecimal("4.94")),
                null, "user-1").toBuilder().id(43L).build();
        when(saveService.saveAluminumCalciumMagnesiumLiming(eq(7L), any(), eq(CalculationOrigin.manual(null)), eq("user-1"))).thenReturn(saved);

        AluminumCalciumMagnesiumLimingRequest request = new AluminumCalciumMagnesiumLimingRequest(
                new SoilSampleRequest(new BigDecimal("0.1"), new BigDecimal("0.1"), new BigDecimal("0.01"),
                        null, new BigDecimal("0.8"), new BigDecimal("7.8"), CationUnit.CMOLC_DM3),
                new BigDecimal("60"), null, null, new BigDecimal("25"), new BigDecimal("3.5"), new BigDecimal("100"),
                null, null, null, "MG", null);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user-1").build();

        ResponseEntity<SoilCalculationResponse> result =
                controller.saveAluminumCalciumMagnesiumLiming(7L, request, null, null, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().id()).isEqualTo(43L);
        assertThat(result.getBody().method()).isEqualTo("LIMING_ALUMINUM_CALCIUM_MAGNESIUM");
        assertThat(result.getBody().source()).contains("5ª Aproximação");
    }

    @Test
    void saveBoletim100Gypsum_validRequest_retorna201EDelegaAoServiceComOSubjectDoJwt() {
        SoilCalculation saved = SoilCalculation.of(
                7L, null, AgronomicMethod.GYPSUM_BOLETIM_100,
                Map.of("clayContent", new BigDecimal("600")),
                Map.of("dosePerHectareKg", new BigDecimal("3600")),
                null, "user-1").toBuilder().id(44L).build();
        when(saveService.saveBoletim100Gypsum(eq(7L), any(), eq(CalculationOrigin.manual(null)), eq("user-1"))).thenReturn(saved);

        Boletim100GypsumRequest request = new Boletim100GypsumRequest(new BigDecimal("600"), ClayUnit.G_KG,
                Boletim100GypsumCrop.COFFEE, new BigDecimal("45"), new BigDecimal("3"), CationUnit.MMOLC_DM3,
                null, "SP", null);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user-1").build();

        ResponseEntity<SoilCalculationResponse> result = controller.saveBoletim100Gypsum(7L, request, null, null, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().id()).isEqualTo(44L);
        assertThat(result.getBody().method()).isEqualTo("GYPSUM_BOLETIM_100");
        assertThat(result.getBody().source()).contains("Boletim Técnico, 100");
    }

    @Test
    void saveSmpLiming_validRequest_retorna201EDelegaAoServiceComOSubjectDoJwt() {
        SoilCalculation saved = SoilCalculation.of(
                7L, null, AgronomicMethod.LIMING_SMP_INDEX,
                Map.of("smpIndex", new BigDecimal("6.5")),
                Map.of("dosePerHectareTons", new BigDecimal("1.1")),
                null, "user-1").toBuilder().id(45L).build();
        when(saveService.saveSmpLiming(eq(7L), any(), eq(CalculationOrigin.manual(null)), eq("user-1"))).thenReturn(saved);

        SmpLimingRequest request = new SmpLimingRequest(new BigDecimal("6.5"), TargetPh.PH_6_0,
                new BigDecimal("100"), null, null, "RS", null, null, null, null);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user-1").build();

        ResponseEntity<SoilCalculationResponse> result = controller.saveSmpLiming(7L, request, null, null, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().id()).isEqualTo(45L);
        assertThat(result.getBody().method()).isEqualTo("LIMING_SMP_INDEX");
        assertThat(result.getBody().source()).contains("2016");
    }

    /* CALC-11: a camada do laudo chega ao serviço, e a resposta traz a origem e as premissas. */
    @Test
    void saveSmpLiming_comCamadaDoLaudo_repassaACamadaEDevolveAOrigem() {
        SoilCalculation saved = SoilCalculation.of(
                7L, null, AgronomicMethod.LIMING_SMP_INDEX,
                Map.of("smpIndex", new BigDecimal("6.5")),
                Map.of("dosePerHectareTons", new BigDecimal("1.1")),
                new SoilReportOrigin(3L, 30L, "laudo.pdf", "Lab X", 0, 20, null, 0),
                "user-1").toBuilder().id(46L).build();
        when(saveService.saveSmpLiming(eq(7L), any(), eq(CalculationOrigin.manual(30L)), eq("user-1"))).thenReturn(saved);

        SmpLimingRequest request = new SmpLimingRequest(new BigDecimal("6.5"), TargetPh.PH_6_0,
                new BigDecimal("100"), null, null, "RS", null, null, null, null);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user-1").build();

        ResponseEntity<SoilCalculationResponse> result = controller.saveSmpLiming(7L, request, 30L, null, jwt);

        assertThat(result.getBody().reportOrigin()).isEqualTo("laudo.pdf, Lab X, camada de 0 a 20 cm");
        assertThat(result.getBody().assumptions()).isEqualTo(AgronomicMethod.LIMING_SMP_INDEX.getAssumptions());
    }
}
