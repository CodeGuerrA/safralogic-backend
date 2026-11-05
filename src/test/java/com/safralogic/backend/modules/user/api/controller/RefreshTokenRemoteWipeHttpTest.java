package com.safralogic.backend.modules.user.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import com.safralogic.backend.modules.user.application.exception.RemoteWipeRequestedException;
import com.safralogic.backend.modules.user.application.facade.AuthFacade;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/** O app lê o código estável do corpo do 401; as demais respostas de erro não ganham o campo. */
@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class RefreshTokenRemoteWipeHttpTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private AuthFacade authFacade;
    @MockitoBean private RateLimitingFilter rateLimitingFilter;

    @BeforeEach
    void letRequestsThrough() throws Exception {
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(
                    invocation.getArgument(0, ServletRequest.class), invocation.getArgument(1, ServletResponse.class));
            return null;
        }).when(rateLimitingFilter).doFilter(any(), any(), any());
    }

    @Test
    void anOldRefreshTokenGets401WithTheStableCode() throws Exception {
        when(authFacade.refreshToken("velho")).thenThrow(new RemoteWipeRequestedException());

        mockMvc.perform(post("/api/v1/auth/refresh-token").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"velho\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REMOTE_WIPE_REQUESTED"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void aNewRefreshTokenPassesAndTheBodyHasNoCode() throws Exception {
        when(authFacade.refreshToken("novo")).thenReturn(new AuthTokenResult("a", "r", 300L));

        mockMvc.perform(post("/api/v1/auth/refresh-token").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"novo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").doesNotExist());
    }
}
