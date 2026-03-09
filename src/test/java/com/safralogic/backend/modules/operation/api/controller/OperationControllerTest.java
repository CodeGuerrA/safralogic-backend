package com.safralogic.backend.modules.operation.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;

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
    private com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler validationHandler;

    @MockitoBean
    private com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler businessHandler;

    @MockitoBean
    private com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler securityHandler;

    @MockitoBean
    private com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler persistenceHandler;

    @MockitoBean
    private com.safralogic.backend.shared.exception.handler.GenericExceptionHandler genericHandler;

    @Test
    @WithMockUser
    void should_ReturnCreated_when_PostOperation() throws Exception {
        // Arrange
        CreateOperationRequest request = new CreateOperationRequest(
                1L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("150.0"), null, null, null, null, null, null, null, null);
        Operation operation = OperationFixture.validPlantingOperation();

        when(facade.createOperation(any())).thenReturn(operation);
        when(mapper.toDomainRequest(any(), anyString())).thenReturn(OperationFixture.validCreatePlantingRequest());

        // Act & Assert
        /** Simulação de Controller respondendo 201 Created para nova Operação. */
        mockMvc.perform(post("/api/v1/operations")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }
}
