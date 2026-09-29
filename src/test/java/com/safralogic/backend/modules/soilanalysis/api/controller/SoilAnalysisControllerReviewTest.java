package com.safralogic.backend.modules.soilanalysis.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapperImpl;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;

/**
 * A borda da revisão (EXT-08) com os tratadores de erro reais: o que interessa
 * aqui é o status que o agrônomo recebe quando manda algo que não serve.
 */
@WebMvcTest(SoilAnalysisController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, SoilAnalysisApiMapperImpl.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class SoilAnalysisControllerReviewTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SoilAnalysisModuleFacade facade;

    private static SoilAnalysisLayer reviewed() {
        return SoilAnalysisLayer.builder()
                .id(10L).soilAnalysisId(1L).rowIndex(0)
                .aluminum(new BigDecimal("1.5"))
                .consistencyStatus(ConsistencyStatus.OK)
                .indexChecks(List.of()).outOfRangeValues(List.of())
                .editedFields(Map.of(EditableLayerField.ALUMINUM, new BigDecimal("15")))
                .build();
    }

    @Test
    void patch_reviewsTheLayerForTheLoggedUser_andReturnsTheOriginalValue() throws Exception {
        when(facade.reviewLayer(eq(1L), eq(10L), any(), any(), eq("agronomo-1"))).thenReturn(reviewed());

        mockMvc.perform(patch("/api/v1/soil-analyses/1/layers/10")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"values\": {\"ALUMINUM\": 1.5}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.editedFields[0].field").value("ALUMINUM"))
                .andExpect(jsonPath("$.editedFields[0].originalValue").value(15));
    }

    /* Na unidade do laudo: a unidade chega ao módulo e a resposta traz o número como impresso. */
    @Test
    void patch_inTheReportUnit_forwardsTheUnitAndReturnsTheReadings() throws Exception {
        SoilAnalysisLayer layer = reviewed().toBuilder()
                .readings(Map.of(EditableLayerField.ALUMINUM,
                        new LayerReading(new BigDecimal("15"), LayerReadingUnit.MMOLC_DM3)))
                .originalReadings(Map.of(EditableLayerField.ALUMINUM,
                        new LayerReading(new BigDecimal("150"), LayerReadingUnit.MMOLC_DM3)))
                .build();
        when(facade.reviewLayer(eq(1L), eq(10L), any(),
                eq(Map.of(EditableLayerField.ALUMINUM, LayerReadingUnit.MMOLC_DM3)), eq("agronomo-1")))
                .thenReturn(layer);

        mockMvc.perform(patch("/api/v1/soil-analyses/1/layers/10")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"values\": {\"ALUMINUM\": 15}, \"units\": {\"ALUMINUM\": \"MMOLC_DM3\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readings[0].field").value("ALUMINUM"))
                .andExpect(jsonPath("$.readings[0].value").value(15))
                .andExpect(jsonPath("$.readings[0].unit").value("MMOLC_DM3"))
                .andExpect(jsonPath("$.editedFields[0].originalReadingValue").value(150))
                .andExpect(jsonPath("$.editedFields[0].originalReadingUnit").value("MMOLC_DM3"));
    }

    /* Campo que não existe é erro de quem chamou (400), não falha do servidor. */
    @Test
    void patch_unknownField_isABadRequest() throws Exception {
        mockMvc.perform(patch("/api/v1/soil-analyses/1/layers/10")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"values\": {\"CALCIO\": 1.5}}"))
                .andExpect(status().isBadRequest());
        verify(facade, never()).reviewLayer(anyLong(), anyLong(), any(), any(), any());
    }

    @Test
    void patch_withoutValues_isABadRequest() throws Exception {
        mockMvc.perform(patch("/api/v1/soil-analyses/1/layers/10")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /* A regra do domínio (negativo, casas demais) chega ao agrônomo como 400. */
    @Test
    void patch_valueTheFieldCannotKeep_isABadRequest() throws Exception {
        when(facade.reviewLayer(anyLong(), anyLong(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Informe pH em água com no máximo 2 casas decimais."));

        mockMvc.perform(patch("/api/v1/soil-analyses/1/layers/10")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"values\": {\"PH_WATER\": 5.125}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void extract_passesForceAndTheLoggedUser() throws Exception {
        mockMvc.perform(post("/api/v1/soil-analyses/1/extract")
                .param("force", "true")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isAccepted());

        verify(facade).reextract(1L, true, "agronomo-1");
    }

    /* SEC-01: excluir laudo de talhão de outro usuário responde 404 e o id vai com o dono do token. */
    @Test
    void delete_ofAnotherUsersReport_isNotFound() throws Exception {
        doThrow(new FarmNotFoundException(
                FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L))
                .when(facade).delete(1L, "outro");

        mockMvc.perform(delete("/api/v1/soil-analyses/1")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("outro"))))
                .andExpect(status().isNotFound());
    }
}
