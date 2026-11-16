package com.safralogic.backend.modules.inventory.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.inventory.api.controller.InventoryController;
import com.safralogic.backend.modules.inventory.api.controller.OperationInputController;
import com.safralogic.backend.modules.inventory.api.mapper.InventoryApiMapper;
import com.safralogic.backend.modules.inventory.application.facade.InventoryModuleFacade;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.*;

@WebMvcTest({ InventoryController.class, OperationInputController.class })
@Import({ SecurityConfig.class, JwtAuthConverter.class, InventoryApiMapper.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class InventoryControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private InventoryModuleFacade facade;
    @MockitoBean private ValidationExceptionHandler validationHandler;
    @MockitoBean private BusinessExceptionHandler businessHandler;
    @MockitoBean private SecurityExceptionHandler securityHandler;
    @MockitoBean private PersistenceExceptionHandler persistenceHandler;
    @MockitoBean private GenericExceptionHandler genericHandler;

    private static InventoryItem item() {
        return InventoryItem.builder().id(1L).farmId(2L).userId("ana").name("Ureia 45%")
                .category(InputCategory.FERTILIZER).unit(InventoryUnit.KG).balance(new BigDecimal("100.000"))
                .averageCost(new BigDecimal("2.5000")).build();
    }

    @Test
    void creatingAnItem_returns201_withTheBalanceAndTheStatus() throws Exception {
        when(facade.createItem(any())).thenReturn(item());

        mockMvc.perform(post("/api/v1/inventory-items").with(csrf()).with(jwt().jwt(j -> j.subject("ana")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"farmId":2,"name":"Ureia 45%","category":"FERTILIZER","unit":"KG",
                         "initialQuantity":100,"initialUnitCost":2.5}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.balance").value(100.0))
                .andExpect(jsonPath("$.stockValue").value(250.0))
                .andExpect(jsonPath("$.status").value("OK"));
    }

    @Test
    void listingItems_usesTheLoggedUser_andTheFilters() throws Exception {
        when(facade.listItems(eq("ana"), any(ItemSearch.class), any()))
                .thenReturn(new PageImpl<>(List.of(item()), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/inventory-items?farmId=2&query=ure&belowMinimum=true")
                .with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Ureia 45%"));
        verify(facade).listItems(eq("ana"), eq(new ItemSearch(2L, "ure", true)), any());
    }

    @Test
    void registeringAnEntry_returns201_withTheMovement() throws Exception {
        when(facade.registerEntry(eq(1L), any(), any(), any(), any(), eq("ana"))).thenReturn(StockMovement.builder()
                .id(5L).itemId(1L).type(MovementType.ENTRY).quantity(BigDecimal.TEN).unitCost(BigDecimal.ONE)
                .totalCost(BigDecimal.TEN).occurredOn(LocalDate.of(2026, 11, 3)).build());

        mockMvc.perform(post("/api/v1/inventory-items/1/entries").with(csrf()).with(jwt().jwt(j -> j.subject("ana")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":10,\"unitCost\":1,\"date\":\"2026-11-03\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ENTRY"));
    }

    @Test
    void theItemsOfAnOperation_comeWithTheShortage() throws Exception {
        when(facade.listOperationInputs(9L, "ana")).thenReturn(List.of(new OperationInputLine(1L, "Ureia 45%",
                InventoryUnit.KG, BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("9"), BigDecimal.ONE, BigDecimal.TEN,
                false)));

        mockMvc.perform(get("/api/v1/operations/9/inputs").with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].shortage").value(9))
                .andExpect(jsonPath("$[0].consumed").value(false));
    }

    @Test
    void replacingTheInputs_returns200() throws Exception {
        when(facade.replaceOperationInputs(eq(9L), any(), eq("ana"))).thenReturn(List.of());

        mockMvc.perform(put("/api/v1/operations/9/inputs").with(csrf()).with(jwt().jwt(j -> j.subject("ana")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"inputs\":[{\"itemId\":1,\"quantity\":12.5}]}"))
                .andExpect(status().isOk());
    }

    @Test
    void deletingAnItem_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/inventory-items/1").with(csrf()).with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isNoContent());
        verify(facade).deleteItem(1L, "ana");
    }

    @Test
    void theExtract_showsWhichOperationEachOutputCameFrom_andNullWhenItWasDeleted() throws Exception {
        StockMovement fromOperation = StockMovement.builder().id(7L).itemId(1L).type(MovementType.OUTPUT)
                .quantity(new BigDecimal("-50")).unitCost(new BigDecimal("3.2")).totalCost(new BigDecimal("-160"))
                .occurredOn(LocalDate.of(2026, 11, 16)).operationId(12L).build();
        StockMovement fromDeleted = StockMovement.builder().id(6L).itemId(1L).type(MovementType.OUTPUT)
                .quantity(new BigDecimal("-5")).unitCost(new BigDecimal("3.2")).totalCost(new BigDecimal("-16"))
                .occurredOn(LocalDate.of(2026, 11, 10)).operationId(9L).build();
        when(facade.listMovements(eq(1L), eq("ana"), any())).thenReturn(new PageImpl<>(List.of(
                new com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry(
                        fromOperation, new com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary(
                                12L, com.safralogic.backend.modules.operation.domain.enums.OperationType.FERTILIZING,
                                LocalDate.of(2026, 11, 16), 1L, "Talhão 01")),
                new com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry(
                        fromDeleted, null))));

        mockMvc.perform(get("/api/v1/inventory-items/1/movements").with(jwt().jwt(j -> j.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].operationId").value(12))
                .andExpect(jsonPath("$.content[0].operation.type").value("FERTILIZING"))
                .andExpect(jsonPath("$.content[0].operation.date").value("2026-11-16"))
                .andExpect(jsonPath("$.content[0].operation.fieldId").value(1))
                .andExpect(jsonPath("$.content[0].operation.fieldName").value("Talhão 01"))
                .andExpect(jsonPath("$.content[1].operationId").value(9))
                .andExpect(jsonPath("$.content[1].operation").doesNotExist());
    }

    @Test
    void withoutAToken_theRouteIsDenied() throws Exception {
        mockMvc.perform(get("/api/v1/inventory-items")).andExpect(status().isUnauthorized());
    }
}
