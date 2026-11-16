package com.safralogic.backend.modules.operation.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Safra encerrada é só leitura: cada rota que escreve numa operação dela responde 422, com a mensagem em português,
 * pelo HTTP de verdade (segurança, validação e o tratador de erros reais). O corpo é o mesmo de qualquer outra
 * recusa por safra encerrada no sistema.
 */
@WebMvcTest(OperationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class OperationReadOnlyCycleHttpTest {

    private static final String UPDATE = """
            {"fieldId": 1, "type": "PLANTING", "date": "2026-03-21", "time": "08:00:00", "area": 10}""";
    private static final String RESCHEDULE = "{\"date\": \"2026-03-22\", \"time\": \"09:00:00\"}";
    private static final String FINALIZE = "{\"completionNotes\": \"Aplicado em todo o talhão\"}";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private OperationModuleFacade facade;
    @MockitoBean private OperationApiMapper mapper;

    private static RequestPostProcessor owner() {
        return jwt().jwt(builder -> builder.subject("dono"));
    }

    @BeforeEach
    void theCycleIsCompleted() {
        when(facade.updateOperation(any())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.rescheduleOperation(anyLong(), anyString(), any(), any())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.finalizeOperation(anyLong(), anyString(), any())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.reopenOperation(anyLong(), anyString())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.restoreOperation(anyLong(), anyString())).thenThrow(ReadOnlyCycleFixture.refusal());
        doThrow(ReadOnlyCycleFixture.refusal()).when(facade).deleteOperation(anyLong(), anyString());
    }

    @Test
    void update_is422() throws Exception {
        mockMvc.perform(put("/api/v1/operations/7").with(csrf()).with(owner())
                .contentType(MediaType.APPLICATION_JSON).content(UPDATE)).andExpect(readOnly());
    }

    @Test
    void reschedule_is422() throws Exception {
        mockMvc.perform(patch("/api/v1/operations/7/reschedule").with(csrf()).with(owner())
                .contentType(MediaType.APPLICATION_JSON).content(RESCHEDULE)).andExpect(readOnly());
    }

    @Test
    void finalize_is422() throws Exception {
        mockMvc.perform(put("/api/v1/operations/7/finalize").with(csrf()).with(owner())
                .contentType(MediaType.APPLICATION_JSON).content(FINALIZE)).andExpect(readOnly());
    }

    @Test
    void reopen_is422() throws Exception {
        mockMvc.perform(put("/api/v1/operations/7/reopen").with(csrf()).with(owner())).andExpect(readOnly());
    }

    @Test
    void restore_is422() throws Exception {
        mockMvc.perform(post("/api/v1/operations/7/restore").with(csrf()).with(owner())).andExpect(readOnly());
    }

    @Test
    void delete_is422() throws Exception {
        mockMvc.perform(delete("/api/v1/operations/7").with(csrf()).with(owner())).andExpect(readOnly());
    }

    private static org.springframework.test.web.servlet.ResultMatcher readOnly() {
        return result -> {
            status().isUnprocessableEntity().match(result);
            jsonPath("$.error").value("Safra encerrada: só leitura").match(result);
            jsonPath("$.messages[0]").value("Safra encerrada: só leitura. Não dá para alterar o que é dela.")
                    .match(result);
        };
    }
}
