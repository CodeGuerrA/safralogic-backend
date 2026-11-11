package com.safralogic.backend.modules.visit.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

/**
 * SEC-02: a foto da visita deixou de ser pública. Sem login não sai; com login,
 * só a foto de uma visita do usuário — a de outro responde "não encontrada".
 */
@WebMvcTest(VisitController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class VisitControllerPhotoAccessTest {

    private static final String PHOTO = "/api/v1/visits/photos/fotos-21-03-2026-a1.jpg";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private VisitModuleFacade facade;
    @MockitoBean private VisitApiMapper mapper;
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
    void getPhoto_withoutLogin_answersUnauthorized() throws Exception {
        mockMvc.perform(get(PHOTO)).andExpect(status().isUnauthorized());

        verify(facade, never()).getPhoto(any(), any());
    }

    @Test
    void getPhoto_photoOfAnotherUsersVisit_answersNotFound() throws Exception {
        when(facade.getPhoto("fotos-21-03-2026-a1.jpg", "outro")).thenThrow(new VisitNotFoundException(null));

        mockMvc.perform(get(PHOTO).with(jwt().jwt(builder -> builder.subject("outro"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void getPhoto_photoOfTheUsersVisit_servesThePhoto() throws Exception {
        when(facade.getPhoto("fotos-21-03-2026-a1.jpg", "dono"))
                .thenReturn(new ByteArrayInputStream(new byte[] { 1, 2, 3 }));

        mockMvc.perform(get(PHOTO).with(jwt().jwt(builder -> builder.subject("dono"))))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[] { 1, 2, 3 }));
    }

    @Test
    void getPhoto_storageFailure_isNotAnsweredAsNotFound() throws Exception {
        when(facade.getPhoto("fotos-21-03-2026-a1.jpg", "dono")).thenThrow(new VisitBusinessException(
                VisitErrorCode.VISIT_READ_FAILED, "storage fora do ar", new RuntimeException("minio")));

        mockMvc.perform(get(PHOTO).with(jwt().jwt(builder -> builder.subject("dono"))))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void getPhoto_photoNotInStorage_answersNotFoundWithABody() throws Exception {
        when(facade.getPhoto("fotos-21-03-2026-a1.jpg", "outro")).thenThrow(new VisitNotFoundException(null));

        mockMvc.perform(get(PHOTO).with(jwt().jwt(builder -> builder.subject("outro"))))
                .andExpect(status().isNotFound())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.emptyString())));
    }
}
