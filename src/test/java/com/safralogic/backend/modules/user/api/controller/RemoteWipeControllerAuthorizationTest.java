package com.safralogic.backend.modules.user.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import com.safralogic.backend.modules.user.api.security.UserAccess;
import com.safralogic.backend.modules.user.application.service.user.RemoteWipeService;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Limpeza remota: só a própria conta aciona (nem o papel DEV) e o status é sempre o do dono do token,
 * porque a rota não recebe id.
 */
@WebMvcTest(RemoteWipeController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, UserAccess.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class RemoteWipeControllerAuthorizationTest {

    private static final String SELF = "kc-agronomo";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private RemoteWipeService service;

    /* O limite por IP derrubaria o teste; aqui só a autorização importa. */
    @MockitoBean private RateLimitingFilter rateLimitingFilter;

    @BeforeEach
    void letRequestsThrough() throws Exception {
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(
                    invocation.getArgument(0, ServletRequest.class), invocation.getArgument(1, ServletResponse.class));
            return null;
        }).when(rateLimitingFilter).doFilter(any(), any(), any());
    }

    private static RequestPostProcessor agronomo() {
        return jwt().jwt(builder -> builder.subject(SELF)).authorities(new SimpleGrantedAuthority("ROLE_AGRONOMO"));
    }

    private static RequestPostProcessor dev() {
        return jwt().jwt(builder -> builder.subject("kc-dev")).authorities(new SimpleGrantedAuthority("ROLE_DEV"));
    }

    @Test
    void theOwnerRequestsTheWipeOfTheirOwnAccount() throws Exception {
        when(service.request(SELF)).thenReturn(Instant.parse("2026-11-05T12:00:00Z"));

        mockMvc.perform(post("/api/v1/users/" + SELF + "/remote-wipe").with(agronomo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wipeRequested").value(true))
                .andExpect(jsonPath("$.requestedAt").value("2026-11-05T12:00:00Z"));
    }

    @Test
    void anotherUsersIdIsForbidden_andNothingIsRecorded() throws Exception {
        mockMvc.perform(post("/api/v1/users/kc-outro/remote-wipe").with(agronomo()))
                .andExpect(status().isForbidden());

        verify(service, never()).request(any());
    }

    @Test
    void theDevRoleCannotWipeSomeoneElsesDevice() throws Exception {
        mockMvc.perform(post("/api/v1/users/" + SELF + "/remote-wipe").with(dev()))
                .andExpect(status().isForbidden());

        verify(service, never()).request(any());
    }

    @Test
    void withoutATokenIs401() throws Exception {
        mockMvc.perform(post("/api/v1/users/" + SELF + "/remote-wipe")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/sync/wipe-status")).andExpect(status().isUnauthorized());
    }

    @Test
    void theStatusIsAlwaysThatOfTheTokenOwner() throws Exception {
        Instant since = Instant.parse("2026-11-01T00:00:00Z");
        when(service.status(eq(SELF), eq(since)))
                .thenReturn(new RemoteWipeService.Status(true, Instant.parse("2026-11-05T12:00:00Z")));

        mockMvc.perform(get("/api/v1/sync/wipe-status").param("since", "2026-11-01T00:00:00Z").with(agronomo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wipeRequested").value(true));

        verify(service).status(SELF, since);
    }
}
