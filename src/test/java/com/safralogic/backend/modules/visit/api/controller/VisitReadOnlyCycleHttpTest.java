package com.safralogic.backend.modules.visit.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

/**
 * Safra encerrada é só leitura: cada rota que escreve numa visita dela, ou cria uma nela, responde 422 com a
 * mensagem em português, pelo HTTP de verdade.
 */
@WebMvcTest(VisitController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class VisitReadOnlyCycleHttpTest {

    private static final String UPDATE = """
            {"title": "Visita", "diagnostico": "d", "atividades": "a", "proximasEtapas": "p"}""";
    private static final String CREATE = "{\"title\": \"Visita\", \"date\": \"2026-03-21\", \"cycleId\": 5}";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private VisitModuleFacade facade;
    @MockitoBean private VisitApiMapper mapper;
    @MockitoBean private RateLimitingFilter rateLimitingFilter;

    private static RequestPostProcessor owner() {
        return jwt().jwt(builder -> builder.subject("dono"));
    }

    @BeforeEach
    void theCycleIsCompleted() throws Exception {
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(
                    invocation.getArgument(0, ServletRequest.class), invocation.getArgument(1, ServletResponse.class));
            return null;
        }).when(rateLimitingFilter).doFilter(any(), any(), any());
        when(facade.createVisit(any())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.updateVisit(any(), anyString())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.finalizeVisit(any(), anyString())).thenThrow(ReadOnlyCycleFixture.refusal());
        when(facade.uploadPhoto(anyLong(), any(), any(), anyString())).thenThrow(ReadOnlyCycleFixture.refusal());
        doThrow(ReadOnlyCycleFixture.refusal()).when(facade).deleteVisit(anyLong(), anyString());
    }

    @Test
    void create_is422() throws Exception {
        mockMvc.perform(post("/api/v1/fields/7/visits").with(csrf()).with(owner())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE)).andExpect(readOnly());
    }

    @Test
    void update_is422() throws Exception {
        mockMvc.perform(put("/api/v1/visits/3").with(csrf()).with(owner())
                .contentType(MediaType.APPLICATION_JSON).content(UPDATE)).andExpect(readOnly());
    }

    @Test
    void finalize_is422() throws Exception {
        mockMvc.perform(put("/api/v1/visits/3/finalize").with(csrf()).with(owner())).andExpect(readOnly());
    }

    @Test
    void delete_is422() throws Exception {
        mockMvc.perform(delete("/api/v1/visits/3").with(csrf()).with(owner())).andExpect(readOnly());
    }

    @Test
    void photoUpload_is422() throws Exception {
        MockMultipartFile photo = new MockMultipartFile("file", "foto.jpg", "image/jpeg", new byte[] { 1, 2 });

        mockMvc.perform(multipart("/api/v1/visits/3/photos").file(photo).with(csrf()).with(owner()))
                .andExpect(readOnly());
    }

    private static ResultMatcher readOnly() {
        return result -> {
            status().isUnprocessableEntity().match(result);
            jsonPath("$.error").value("Safra encerrada: só leitura").match(result);
            jsonPath("$.messages[0]").value("Safra encerrada: só leitura. Não dá para alterar o que é dela.")
                    .match(result);
        };
    }
}
