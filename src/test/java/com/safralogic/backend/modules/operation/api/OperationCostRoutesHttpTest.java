package com.safralogic.backend.modules.operation.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.operation.api.controller.OperationController;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapperImpl;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacadeImpl;
import com.safralogic.backend.modules.operation.application.service.*;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * As duas rotas novas pelo HTTP de verdade: segurança, validação e tratador de erros reais, com a facade e o guard
 * também reais (para provar que a safra de outro usuário responde 404). Só os serviços ficam simulados.
 * Fonte: security-fundamentals.md item 1 (autorização por objeto) e api-design.md item 4 (de outro dono é 404).
 */
@WebMvcTest(OperationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, OperationModuleFacadeImpl.class, OperationAccessGuard.class,
        OperationApiMapperImpl.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class OperationCostRoutesHttpTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private UpdateOperationCostService updateCostService;
    @MockitoBean private ListOperationsByCycleService listByCycleService;
    @MockitoBean private CycleModuleFacade cycleModuleFacade;
    @MockitoBean private FieldModuleFacade fieldModuleFacade;
    @MockitoBean private CreateOperationService createService;
    @MockitoBean private FindOperationService findService;
    @MockitoBean private ListOperationService listService;
    @MockitoBean private UpdateOperationService updateService;
    @MockitoBean private FinalizeOperationService finalizeService;
    @MockitoBean private ReopenOperationService reopenService;
    @MockitoBean private DeleteOperationService deleteService;
    @MockitoBean private RescheduleOperationService rescheduleService;
    @MockitoBean private RestoreOperationService restoreService;
    @MockitoBean private FindOperationsByFieldNameService findByFieldNameService;
    @MockitoBean private FindPendingOperationsByFieldNameService findPendingByFieldNameService;
    @MockitoBean private ListScheduledOperationsService listScheduledService;
    @MockitoBean private ListPendingOperationSummariesService pendingSummariesService;

    private static Operation completed(BigDecimal cost) {
        return Operation.builder().id(5L).fieldId(7L).cycleId(9L).type(OperationType.SPRAYING)
                .status(OperationStatus.COMPLETED).cost(cost).build();
    }

    private org.springframework.test.web.servlet.ResultActions patchCost(String body, String subject) throws Exception {
        return mockMvc.perform(patch("/api/v1/operations/5/cost").with(csrf()).with(jwt().jwt(j -> j.subject(subject)))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void patchWithoutToken_is401_andReachesNoService() throws Exception {
        mockMvc.perform(patch("/api/v1/operations/5/cost").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"cost\": 10.00}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(updateCostService);
    }

    @Test
    void patchWithAValidCost_is200WithTheOperation_andTheOwnerComesFromTheToken() throws Exception {
        when(updateCostService.execute(eq(5L), any(), eq("ana"))).thenReturn(completed(new BigDecimal("1533.95")));

        // Um userId no corpo é ignorado: o dono é sempre o do token.
        patchCost("{\"cost\": 1533.95, \"userId\": \"bob\"}", "ana")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.cost").value(1533.95));

        verify(updateCostService).execute(5L, new BigDecimal("1533.95"), "ana");
    }

    @Test
    void patchWithNullCost_clearsIt() throws Exception {
        when(updateCostService.execute(eq(5L), any(), eq("ana"))).thenReturn(completed(null));

        patchCost("{\"cost\": null}", "ana").andExpect(status().isOk());

        verify(updateCostService).execute(5L, null, "ana");
    }

    @Test
    void negativeCost_is400WithTheMessage_andDoesNotReachTheService() throws Exception {
        patchCost("{\"cost\": -1}", "ana")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Erro de validação"))
                .andExpect(jsonPath("$.messages[1]").value("O custo não pode ser negativo."));

        verify(updateCostService, never()).execute(any(), any(), any());
    }

    @Test
    void tooManyDecimalsOrIntegerDigits_is400() throws Exception {
        patchCost("{\"cost\": 10.001}", "ana").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[1]").value(
                        "O custo deve ter até 10 dígitos inteiros e 2 casas decimais (centavos)."));
        patchCost("{\"cost\": 10000000000}", "ana").andExpect(status().isBadRequest());
        patchCost("{\"cost\": \"abc\"}", "ana").andExpect(status().isBadRequest());

        verify(updateCostService, never()).execute(any(), any(), any());
    }

    @Test
    void anotherOwnersOperation_is404() throws Exception {
        when(updateCostService.execute(eq(5L), any(), eq("bob"))).thenThrow(
                new OperationNotFoundException(OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada", 5L));

        patchCost("{\"cost\": 10}", "bob").andExpect(status().isNotFound());
    }

    @Test
    void aCompletedCycle_is422WithTheCostMessage() throws Exception {
        when(updateCostService.execute(eq(5L), any(), eq("ana"))).thenThrow(new OperationBusinessException(
                OperationErrorCode.OPERATION_COST_CYCLE_COMPLETED, "log", 5L));

        patchCost("{\"cost\": 10}", "ana")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.messages[0]").value("Safra encerrada: o custo não muda depois do encerramento."));
    }

    @Test
    void listWithoutCost_callsTheFilteredListing_afterCheckingTheCycleOwner() throws Exception {
        when(listByCycleService.executeWithoutCost(eq(9L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(completed(null))));

        mockMvc.perform(get("/api/v1/cycles/9/operations").param("withoutCost", "true")
                .with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].cost").doesNotExist());

        verify(cycleModuleFacade).findById(9L, "ana");
        verify(listByCycleService, never()).execute(any(), any());
    }

    @Test
    void listWithoutTheParameter_keepsListingEveryOperation() throws Exception {
        when(listByCycleService.execute(eq(9L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(completed(new BigDecimal("1.00")))));

        mockMvc.perform(get("/api/v1/cycles/9/operations").with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].cost").value(1.0));

        verify(listByCycleService, never()).executeWithoutCost(any(), any());
    }

    @Test
    void listWithoutCostOfAnotherOwnersCycle_is404_andNothingIsListed() throws Exception {
        doThrow(new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado", 9L))
                .when(cycleModuleFacade).findById(9L, "bob");

        mockMvc.perform(get("/api/v1/cycles/9/operations").param("withoutCost", "true")
                .with(jwt().jwt(j -> j.subject("bob"))))
                .andExpect(status().isNotFound());

        verifyNoInteractions(listByCycleService);
    }
}
