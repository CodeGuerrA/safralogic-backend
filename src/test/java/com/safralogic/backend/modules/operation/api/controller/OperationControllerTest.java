package com.safralogic.backend.modules.operation.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.*;

@WebMvcTest(OperationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class OperationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OperationModuleFacade facade;

    @MockitoBean
    private OperationApiMapper mapper;

    @MockitoBean
    private ValidationExceptionHandler validationHandler;

    @MockitoBean
    private BusinessExceptionHandler businessHandler;

    @MockitoBean
    private SecurityExceptionHandler securityHandler;

    @MockitoBean
    private PersistenceExceptionHandler persistenceHandler;

    @MockitoBean
    private GenericExceptionHandler genericHandler;

    @Test
    void should_ReturnCreated_when_PostOperation() throws Exception {
        // Arrange
        CreateOperationRequest request = new CreateOperationRequest(
                1L, null, OperationType.PLANTING, null, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("150.0"), null, null, null, null, null, null, null, null, null, null, null);
        Operation operation = OperationFixture.validPlantingOperation();

        when(facade.createOperation(any())).thenReturn(new CreateOperationResult(operation, true));
        when(mapper.toDomainRequest(any(), anyString())).thenReturn(OperationFixture.validCreatePlantingRequest());

        // Act & Assert
        /** Simulação de Controller respondendo 201 Created para nova Operação. */
        mockMvc.perform(post("/api/v1/operations")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    void should_ReturnOk_when_PostOperationWithAClientRequestIdAlreadyUsed() throws Exception {
        // Reenvio do app offline: nada é criado, o app recebe 200 com a operação da primeira vez.
        CreateOperationRequest request = new CreateOperationRequest(
                1L, null, OperationType.PLANTING, null, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("150.0"), null, null, null, null, null, null, null, null, null,
                java.util.UUID.randomUUID(), null);
        when(facade.createOperation(any()))
                .thenReturn(new CreateOperationResult(OperationFixture.validPlantingOperation(), false));
        when(mapper.toDomainRequest(any(), anyString())).thenReturn(OperationFixture.validCreatePlantingRequest());

        mockMvc.perform(post("/api/v1/operations")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void should_ReopenForTheTokenUser_when_PutReopen() throws Exception {
        // O dono vem do token, nunca do corpo: a facade recebe o subject do JWT.
        when(facade.reopenOperation(7L, "user-test")).thenReturn(OperationFixture.validPlantingOperation());

        mockMvc.perform(put("/api/v1/operations/7/reopen")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test"))))
                .andExpect(status().isOk());

        verify(facade).reopenOperation(7L, "user-test");
    }

    @Test
    void should_SendTheNotesToTheFacade_when_PutFinalizeWithBody() throws Exception {
        when(facade.finalizeOperation(7L, "user-test", "Aplicado em todo o talhão"))
                .thenReturn(OperationFixture.validPlantingOperation());

        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"completionNotes\":\"Aplicado em todo o talhão\"}"))
                .andExpect(status().isOk());

        verify(facade).finalizeOperation(7L, "user-test", "Aplicado em todo o talhão");
    }

    @Test
    void should_Return400AndNotFinalize_when_PutFinalizeWithBlankNotes() throws Exception {
        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"completionNotes\":\"   \"}"))
                .andExpect(status().isBadRequest());

        verify(facade, never()).finalizeOperation(anyLong(), anyString(), anyString());
    }

    @Test
    void should_Return400_when_PutFinalizeWithEmptyObjectOrOverTheLimit() throws Exception {
        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"completionNotes\":\"" + "a".repeat(2001) + "\"}"))
                .andExpect(status().isBadRequest());

        verify(facade, never()).finalizeOperation(anyLong(), anyString(), anyString());
    }

    @Test
    void should_FinalizeWithoutNotesAndSendDeprecation_when_PutFinalizeHasNoBody() throws Exception {
        // App do celular antigo: PUT sem corpo e sem Content-Type. Tem de finalizar, não responder 400.
        when(facade.finalizeOperation(7L, "user-test", null)).thenReturn(OperationFixture.validPlantingOperation());

        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test"))))
                .andExpect(status().isOk())
                .andExpect(header().string("Deprecation", "@1794787200"));

        verify(facade).finalizeOperation(7L, "user-test", null);
    }

    @Test
    void should_FinalizeWithoutNotes_when_PutFinalizeHasEmptyBodyWithJsonContentType() throws Exception {
        when(facade.finalizeOperation(7L, "user-test", null)).thenReturn(OperationFixture.validPlantingOperation());

        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(header().string("Deprecation", "@1794787200"));
    }

    @Test
    void should_NotSendDeprecation_when_PutFinalizeHasBody() throws Exception {
        when(facade.finalizeOperation(7L, "user-test", "Feito")).thenReturn(OperationFixture.validPlantingOperation());

        mockMvc.perform(put("/api/v1/operations/7/finalize")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("user-test")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"completionNotes\":\"Feito\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Deprecation"));
    }
}
