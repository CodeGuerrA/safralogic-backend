package com.safralogic.backend.modules.cycle.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacadeImpl;
import com.safralogic.backend.modules.cycle.application.service.CompleteCycleService;
import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.CycleSeasonService;
import com.safralogic.backend.modules.cycle.application.service.FindCycleByIdService;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * As três rotas da safra (colheita, resultado e comparativo) pelo HTTP de verdade: segurança, validação e o
 * tratador de erros reais. A facade e o guard também são os reais, para provar que a safra de outro usuário
 * responde 404 (e igual à que não existe), e só os serviços e o talhão ficam simulados.
 * Fonte: security-fundamentals.md item 1 (autorização por objeto) e api-design.md (contrato se prova na borda).
 */
@WebMvcTest(CycleController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, CycleModuleFacadeImpl.class, CycleAccessGuard.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class CycleSeasonRoutesHttpTest {

    private static final String HARVEST = "{\"harvestedBags\": 500, \"harvestedAreaHectares\": 8, \"salePricePerBag\": 70.00}";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private FindCycleByIdService findCycleByIdService;
    @MockitoBean private FieldModuleFacade fieldModuleFacade;
    @MockitoBean private CycleSeasonService cycleSeasonService;
    @MockitoBean private CreateCycleService createCycleService;
    @MockitoBean private CompleteCycleService completeCycleService;
    @MockitoBean private ListCyclesService listCyclesService;
    @MockitoBean private CycleApiMapper cycleApiMapper;

    private void theCycleBelongsTo(String owner) {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.ACTIVE).build();
        when(findCycleByIdService.execute(5L)).thenReturn(cycle);
        doThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L))
                .when(fieldModuleFacade).findFieldById(eq(7L), any());
        doReturn(Field.builder().id(7L).area(BigDecimal.TEN).build()).when(fieldModuleFacade).findFieldById(7L, owner);
    }

    private void nothingExists() {
        when(findCycleByIdService.execute(anyLong())).thenThrow(new CycleNotFoundException(
                CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado: id=99", 99L));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor as(String user) {
        return jwt().jwt(builder -> builder.subject(user));
    }

    @Test
    void harvest_ofTheOwner_isRecorded() throws Exception {
        theCycleBelongsTo("dono");
        Cycle saved = Cycle.builder().id(5L).build();
        when(cycleSeasonService.recordHarvest(any(), any())).thenReturn(saved);
        when(cycleApiMapper.toResponse(saved)).thenReturn(new CycleResponse(5L, 7L, "Safra", "Soja",
                LocalDate.of(2025, 10, 1), null, CycleStatus.ACTIVE, null, null, null, null, null, null));

        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("dono"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST)).andExpect(status().isOk());
    }

    @Test
    void harvest_ofAnotherUsersCycle_is404_andNothingIsWritten() throws Exception {
        theCycleBelongsTo("dono");

        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("intruso"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST))
                .andExpect(status().isNotFound());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void harvest_ofAnotherUsersCycle_answersExactlyLikeACycleThatDoesNotExist() throws Exception {
        theCycleBelongsTo("dono");
        nothingExists();

        String otherOwner = mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("intruso"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        String unknown = mockMvc.perform(put("/api/v1/cycles/99/harvest").with(csrf()).with(as("intruso"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();

        // Só o caminho muda (/5 e /99): título, mensagens e status são os mesmos.
        org.assertj.core.api.Assertions.assertThat(withoutVolatileFields(otherOwner, "5"))
                .isEqualTo(withoutVolatileFields(unknown, "99"));
    }

    @Test
    void harvest_inACompletedCycle_is422_andNothingIsWritten() throws Exception {
        theCycleBelongsTo("dono");
        when(findCycleByIdService.execute(5L)).thenReturn(
                Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build());

        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("dono"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("Safra encerrada: só leitura"));

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void harvest_inAnotherUsersCompletedCycle_is404_notTheReadOnlyRefusal() throws Exception {
        theCycleBelongsTo("dono");
        when(findCycleByIdService.execute(5L)).thenReturn(
                Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build());

        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("intruso"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST))
                .andExpect(status().isNotFound());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void harvest_withNegativeBags_is400_andNothingIsWritten() throws Exception {
        theCycleBelongsTo("dono");

        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("dono"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"harvestedBags\": -1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(cycleSeasonService);
        verify(findCycleByIdService, never()).execute(anyLong());
    }

    @Test
    void harvest_whenAnotherRequestChangedTheCycle_is409() throws Exception {
        theCycleBelongsTo("dono");
        when(cycleSeasonService.recordHarvest(any(), any())).thenThrow(new CycleBusinessException(
                CycleErrorCode.CYCLE_CONCURRENT_MODIFICATION, "Safra alterada por outra requisição: id=5"));

        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).with(as("dono"))
                .contentType(MediaType.APPLICATION_JSON).content(HARVEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("A safra foi alterada por outra requisição"));
    }

    // ---- PATCH /cycles/{id}/expected-price ----

    private static final String EXPECTED_PRICE = "{\"expectedSalePricePerBag\": 120.00}";

    private org.springframework.test.web.servlet.ResultActions patchPrice(String user, long cycleId, String body)
            throws Exception {
        return mockMvc.perform(patch("/api/v1/cycles/" + cycleId + "/expected-price").with(csrf()).with(as(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void expectedPrice_ofTheOwner_isRecordedAndTheCycleReturned() throws Exception {
        theCycleBelongsTo("dono");
        Cycle saved = Cycle.builder().id(5L).build();
        when(cycleSeasonService.changeExpectedSalePrice(any(), eq(new BigDecimal("120.00")))).thenReturn(saved);
        when(cycleApiMapper.toResponse(saved)).thenReturn(new CycleResponse(5L, 7L, "Safra", "Soja",
                LocalDate.of(2025, 10, 1), null, CycleStatus.ACTIVE, null, null, null, null, null,
                new BigDecimal("120.00")));

        patchPrice("dono", 5, EXPECTED_PRICE).andExpect(status().isOk())
                .andExpect(jsonPath("$.expectedSalePricePerBag").value(120.00));
    }

    @Test
    void expectedPrice_null_clearsIt() throws Exception {
        theCycleBelongsTo("dono");
        Cycle saved = Cycle.builder().id(5L).build();
        when(cycleSeasonService.changeExpectedSalePrice(any(), eq(null))).thenReturn(saved);
        when(cycleApiMapper.toResponse(saved)).thenReturn(new CycleResponse(5L, 7L, "Safra", "Soja",
                LocalDate.of(2025, 10, 1), null, CycleStatus.ACTIVE, null, null, null, null, null, null));

        patchPrice("dono", 5, "{\"expectedSalePricePerBag\": null}").andExpect(status().isOk());

        verify(cycleSeasonService).changeExpectedSalePrice(any(), eq(null));
    }

    @Test
    void expectedPrice_zeroOrNegative_is400_andNothingIsWritten() throws Exception {
        theCycleBelongsTo("dono");

        patchPrice("dono", 5, "{\"expectedSalePricePerBag\": 0}").andExpect(status().isBadRequest());
        patchPrice("dono", 5, "{\"expectedSalePricePerBag\": -3.50}").andExpect(status().isBadRequest());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void expectedPrice_withMoreThanTwoDecimals_is400() throws Exception {
        theCycleBelongsTo("dono");

        patchPrice("dono", 5, "{\"expectedSalePricePerBag\": 120.555}").andExpect(status().isBadRequest());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void expectedPrice_ofAnotherUsersCycle_is404_andNothingIsWritten() throws Exception {
        theCycleBelongsTo("dono");

        patchPrice("intruso", 5, EXPECTED_PRICE).andExpect(status().isNotFound());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void expectedPrice_ofAnotherUsersCycle_answersExactlyLikeACycleThatDoesNotExist() throws Exception {
        theCycleBelongsTo("dono");
        nothingExists();

        String otherOwner = patchPrice("intruso", 5, EXPECTED_PRICE).andExpect(status().isNotFound()).andReturn()
                .getResponse().getContentAsString();
        String unknown = patchPrice("intruso", 99, EXPECTED_PRICE).andExpect(status().isNotFound()).andReturn()
                .getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(withoutVolatileFields(otherOwner, "5").replace("expected-price", "X"))
                .isEqualTo(withoutVolatileFields(unknown, "99").replace("expected-price", "X"));
    }

    @Test
    void expectedPrice_inACompletedCycle_is422_andNothingIsWritten() throws Exception {
        theCycleBelongsTo("dono");
        when(findCycleByIdService.execute(5L)).thenReturn(
                Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build());

        patchPrice("dono", 5, EXPECTED_PRICE).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("Safra encerrada: só leitura"));

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void expectedPrice_inAnotherUsersCompletedCycle_is404_notTheReadOnlyRefusal() throws Exception {
        theCycleBelongsTo("dono");
        when(findCycleByIdService.execute(5L)).thenReturn(
                Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build());

        patchPrice("intruso", 5, EXPECTED_PRICE).andExpect(status().isNotFound());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void expectedPrice_whenAnotherRequestChangedTheCycle_is409() throws Exception {
        theCycleBelongsTo("dono");
        when(cycleSeasonService.changeExpectedSalePrice(any(), any())).thenThrow(new CycleBusinessException(
                CycleErrorCode.CYCLE_CONCURRENT_MODIFICATION, "Safra alterada por outra requisição: id=5"));

        patchPrice("dono", 5, EXPECTED_PRICE).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("A safra foi alterada por outra requisição"));
    }

    @Test
    void expectedPrice_requiresAToken() throws Exception {
        mockMvc.perform(patch("/api/v1/cycles/5/expected-price").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(EXPECTED_PRICE)).andExpect(status().isUnauthorized());
    }

    @Test
    void result_ofAnotherUsersCycle_is404() throws Exception {
        theCycleBelongsTo("dono");

        mockMvc.perform(get("/api/v1/cycles/5/result").with(as("intruso"))).andExpect(status().isNotFound());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void cycleResultsOfAnotherUsersField_is404() throws Exception {
        when(fieldModuleFacade.findFieldById(7L, "intruso")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        mockMvc.perform(get("/api/v1/fields/7/cycles/results").with(as("intruso"))).andExpect(status().isNotFound());

        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void theThreeRoutes_requireAToken() throws Exception {
        mockMvc.perform(put("/api/v1/cycles/5/harvest").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(HARVEST)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/cycles/5/result")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/fields/7/cycles/results")).andExpect(status().isUnauthorized());
    }

    /** Tira o carimbo de hora e o caminho do corpo de erro, que mudam de uma chamada para a outra. */
    private static String withoutVolatileFields(String body, String id) {
        return body.replaceAll("\"timestamp\":\"[^\"]*\",?", "").replace("/cycles/" + id + "/", "/cycles/ID/");
    }
}
