package com.safralogic.backend.modules.zarc.api.controller;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.zarc.application.exception.ZarcBusinessException;
import com.safralogic.backend.modules.zarc.application.facade.CyclePlanWriter;
import com.safralogic.backend.modules.zarc.domain.dto.SavedPlan;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.ZarcErrorCode;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;
import com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ExceptionResponseBuilder;
import com.safralogic.backend.shared.exception.handler.GenericExceptionHandler;
import com.safralogic.backend.shared.exception.handler.I18nMessageResolver;
import com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler;
import com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler;

@WebMvcTest(ZarcPlanController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AdvancedGlobalExceptionHandler.class,
        BusinessExceptionHandler.class, I18nMessageResolver.class, ExceptionResponseBuilder.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class ZarcPlanControllerTest {

    private static final String BODY = "{\"cultivarCycleCode\":20,\"plannedPlantingDate\":\"2026-10-15\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CyclePlanWriter planWriter;
    @MockitoBean
    private ValidationExceptionHandler validationHandler;
    @MockitoBean
    private SecurityExceptionHandler securityHandler;
    @MockitoBean
    private PersistenceExceptionHandler persistenceHandler;
    @MockitoBean
    private GenericExceptionHandler genericHandler;

    private static PlantingEvaluation evaluation(PlantingEvaluationStatus status, int risk) {
        return new PlantingEvaluation(status, LocalDate.of(2026, 10, 15), 29, risk, "Port.398_de_11-11-2026",
                "2026/2027", 20, "SEQUEIRO", 1, true, null);
    }

    @Test
    @DisplayName("PUT grava o plano e devolve o veredito do ZARC sobre a data prevista")
    void savePlan_validPlan_gravaERetornaVerdict() throws Exception {
        when(planWriter.savePlan(55L, "user-a", 20, LocalDate.of(2026, 10, 15))).thenReturn(new SavedPlan(
                new ZarcCyclePlan(20, LocalDate.of(2026, 10, 15)), evaluation(PlantingEvaluationStatus.IN_WINDOW, 30)));

        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cycleId").value(55))
                .andExpect(jsonPath("$.cultivarCycleCode").value(20))
                .andExpect(jsonPath("$.cultivarCycleLabel").value("Grupo I"))
                .andExpect(jsonPath("$.plannedPlantingDate").value("2026-10-15"))
                .andExpect(jsonPath("$.evaluation.status").value("IN_WINDOW"))
                .andExpect(jsonPath("$.evaluation.riskPercent").value(30));
    }

    @Test
    @DisplayName("Data fora da janela não bloqueia: 200 com OUT_OF_WINDOW")
    void savePlan_dateForaDaWindow_responde200ComOutOfWindow() throws Exception {
        when(planWriter.savePlan(55L, "user-a", 20, LocalDate.of(2026, 10, 15))).thenReturn(new SavedPlan(
                new ZarcCyclePlan(20, LocalDate.of(2026, 10, 15)), evaluation(PlantingEvaluationStatus.OUT_OF_WINDOW, 0)));

        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluation.status").value("OUT_OF_WINDOW"))
                .andExpect(jsonPath("$.evaluation.riskPercent").value(0));
    }

    @ParameterizedTest(name = "corpo {0} responde 400 e nada é gravado")
    @ValueSource(strings = { "{}", "{\"cultivarCycleCode\":20}", "{\"plannedPlantingDate\":\"2026-10-15\"}",
            "{\"cultivarCycleCode\":20,\"plannedPlantingDate\":\"15/10/2026\"}",
            "{\"cultivarCycleCode\":20,\"plannedPlantingDate\":\"2026-02-31\"}",
            "{\"cultivarCycleCode\":\"vinte\",\"plannedPlantingDate\":\"2026-10-15\"}" })
    @DisplayName("PUT do plano sem campo obrigatório ou com data inválida é 400")
    void savePlan_bodyInvalido_respondeBadRequestESemGravar(String body) throws Exception {
        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());

        verifyNoInteractions(planWriter);
    }

    @Test
    @DisplayName("Safra de outra conta: 404, igual a safra que não existe")
    void savePlan_cycleOfOtherOwner_respondeNotFound() throws Exception {
        when(planWriter.savePlan(eq(55L), eq("user-b"), anyInt(), any())).thenThrow(
                new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado: id=55", 55L));

        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-b")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Safra encerrada é só leitura: 422")
    void savePlan_completedCycle_respondeUnprocessable() throws Exception {
        when(planWriter.savePlan(eq(55L), eq("user-a"), anyInt(), any())).thenThrow(
                new CycleBusinessException(CycleErrorCode.CYCLE_READ_ONLY, "Safra encerrada: só leitura. cycleId=55"));

        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Grupo de cultivar fora da janela do talhão: 422 com o motivo no code")
    void savePlan_cultivarCycleForaDaWindow_respondeUnprocessable() throws Exception {
        when(planWriter.savePlan(eq(55L), eq("user-a"), anyInt(), any())).thenThrow(new ZarcBusinessException(
                ZarcErrorCode.CULTIVAR_CYCLE_NOT_IN_WINDOW, "sem o grupo 20", "CYCLE_NOT_IN_WINDOW"));

        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("CYCLE_NOT_IN_WINDOW"));
    }

    @Test
    @DisplayName("Janela indisponível: 422, com o status da janela no code")
    void savePlan_windowUnavailable_respondeUnprocessable() throws Exception {
        when(planWriter.savePlan(eq(55L), eq("user-a"), anyInt(), any())).thenThrow(new ZarcBusinessException(
                ZarcErrorCode.WINDOW_UNAVAILABLE, "indisponível", "MUNICIPALITY_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/cycles/55/planting-plan").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MUNICIPALITY_NOT_FOUND"));
    }
}
