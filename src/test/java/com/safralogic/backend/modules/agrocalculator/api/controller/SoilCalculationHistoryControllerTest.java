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

import com.safralogic.backend.modules.agrocalculator.api.dto.request.SoilSampleRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilCalculationResponse;
import com.safralogic.backend.modules.agrocalculator.application.service.DeleteSoilCalculationService;
import com.safralogic.backend.modules.agrocalculator.application.service.ListSoilCalculationsService;
import com.safralogic.backend.modules.agrocalculator.application.service.SaveSoilCalculationService;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;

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
                "user-1").toBuilder().id(42L).build();
        when(saveService.saveCationBalance(eq(7L), any(), eq("user-1"))).thenReturn(saved);

        SoilSampleRequest request = new SoilSampleRequest(
                new BigDecimal("0.4"), new BigDecimal("0.1"), new BigDecimal("0.05"),
                null, new BigDecimal("1.5"), new BigDecimal("5.2"), CationUnit.CMOLC_DM3);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user-1").build();

        ResponseEntity<SoilCalculationResponse> result = controller.saveCationBalance(7L, request, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().id()).isEqualTo(42L);
        assertThat(result.getBody().method()).isEqualTo("CATION_BALANCE");
        assertThat(result.getBody().source()).contains("ANDA");
        assertThat(result.getBody().result()).containsKey("calciumMagnesiumRatio");
    }
}
