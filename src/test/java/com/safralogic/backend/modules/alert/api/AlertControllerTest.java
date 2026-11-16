package com.safralogic.backend.modules.alert.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.alert.api.controller.AlertController;
import com.safralogic.backend.modules.alert.api.dto.response.AlertResponse;
import com.safralogic.backend.modules.alert.api.mapper.AlertApiMapper;
import com.safralogic.backend.modules.alert.application.facade.AlertModuleFacade;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.*;

@WebMvcTest(AlertController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AlertControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AlertModuleFacade facade;
    @MockitoBean private AlertApiMapper mapper;
    @MockitoBean private ValidationExceptionHandler validationHandler;
    @MockitoBean private BusinessExceptionHandler businessHandler;
    @MockitoBean private SecurityExceptionHandler securityHandler;
    @MockitoBean private PersistenceExceptionHandler persistenceHandler;
    @MockitoBean private GenericExceptionHandler genericHandler;

    private AlertResponse response() {
        return new AlertResponse(1L, AlertType.OVERDUE_OPERATION, AlertSeverity.HIGH, "Atrasada", 5L, "Fazenda", 10L,
                "Talhão", 7L, LocalDate.of(2026, 11, 10), 6, false, false, null, null, LocalDateTime.of(2026, 11, 16, 6, 0));
    }

    @Test
    void list_returnsThePageOfTheTokenUser_defaultOpenOnly() throws Exception {
        Alert alert = Alert.builder().id(1L).userId("ana").build();
        when(facade.list(eq("ana"), eq(false), any()))
                .thenReturn(new PageImpl<>(List.of(alert), PageRequest.of(0, 20), 1));
        when(mapper.toResponse(alert)).thenReturn(response());

        mockMvc.perform(get("/api/v1/alerts").with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("OVERDUE_OPERATION"));
    }

    @Test
    void list_includeResolved_isPassedToTheFacade() throws Exception {
        when(facade.list(eq("ana"), eq(true), any())).thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/v1/alerts?includeResolved=true").with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk());

        verify(facade).list(eq("ana"), eq(true), any());
    }

    @Test
    void unreadCount_returnsTheNumber() throws Exception {
        when(facade.countUnread("ana")).thenReturn(3L);

        mockMvc.perform(get("/api/v1/alerts/unread-count").with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3));
    }

    @Test
    void markRead_usesTheTokenUser_neverTheBody() throws Exception {
        Alert alert = Alert.builder().id(1L).userId("ana").build();
        when(facade.markRead(1L, "ana")).thenReturn(alert);
        when(mapper.toResponse(alert)).thenReturn(response());

        mockMvc.perform(put("/api/v1/alerts/1/read").with(csrf()).with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk());

        verify(facade).markRead(1L, "ana");
    }

    @Test
    void markAllRead_returnsHowManyUpdated() throws Exception {
        when(facade.markAllRead("ana")).thenReturn(4);

        mockMvc.perform(put("/api/v1/alerts/read-all").with(csrf()).with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(4));
    }

    @Test
    void list_withoutToken_is401() throws Exception {
        mockMvc.perform(get("/api/v1/alerts")).andExpect(status().isUnauthorized());
    }

    @Test
    void markRead_nonNumericId_is400() throws Exception {
        mockMvc.perform(put("/api/v1/alerts/abc/read").with(csrf()).with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().is4xxClientError());
    }
}
