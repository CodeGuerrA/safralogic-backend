package com.safralogic.backend.modules.inventory.api.controller;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.inventory.api.dto.request.AdjustStockRequest;
import com.safralogic.backend.modules.inventory.api.dto.request.CreateInventoryItemRequest;
import com.safralogic.backend.modules.inventory.api.dto.request.RegisterEntryRequest;
import com.safralogic.backend.modules.inventory.api.dto.request.UpdateInventoryItemRequest;
import com.safralogic.backend.modules.inventory.api.dto.response.InventoryItemResponse;
import com.safralogic.backend.modules.inventory.api.dto.response.StockMovementResponse;
import com.safralogic.backend.modules.inventory.api.mapper.InventoryApiMapper;
import com.safralogic.backend.modules.inventory.application.facade.InventoryModuleFacade;
import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.UpdateInventoryItemService;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/inventory-items")
@RequiredArgsConstructor
@Tag(name = "Inventory", description = "Estoque de insumos por fazenda, com extrato de lançamentos")
public class InventoryController {

    private final InventoryModuleFacade facade;
    private final InventoryApiMapper mapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um insumo no depósito de uma fazenda do usuário")
    public InventoryItemResponse create(@Valid @RequestBody CreateInventoryItemRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        log.info("context=InventoryController, action=create, farmId={}, userId={}", request.farmId(), userId);
        return mapper.toResponse(facade.createItem(new CreateInventoryItemService.Request(request.farmId(),
                request.name(), request.category(), request.unit(), request.minimumBalance(),
                request.initialQuantity(), request.initialUnitCost(), userId)));
    }

    @GetMapping
    @Operation(summary = "Lista os insumos do usuário, paginada (20 por página), por nome")
    public Page<InventoryItemResponse> list(
            @RequestParam(required = false) Long farmId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "false") boolean belowMinimum,
            @ParameterObject @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return facade.listItems(jwt.getSubject(), new ItemSearch(farmId, query, belowMinimum), pageable)
                .map(mapper::toResponse);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Busca um insumo; o de outro usuário responde 404")
    public InventoryItemResponse findById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(facade.findItem(id, jwt.getSubject()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Muda nome, grupo e estoque mínimo (a unidade e o saldo não mudam por aqui)")
    public InventoryItemResponse update(@PathVariable Long id, @Valid @RequestBody UpdateInventoryItemRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(facade.updateItem(new UpdateInventoryItemService.Request(id, request.name(),
                request.category(), request.minimumBalance(), jwt.getSubject())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Tira o insumo do cadastro; o extrato fica. Recusa se uma operação pendente o usa (409)")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        facade.deleteItem(id, jwt.getSubject());
    }

    @PostMapping("/{id}/entries")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra uma compra: soma ao saldo e refaz o custo médio ponderado")
    public StockMovementResponse registerEntry(@PathVariable Long id, @Valid @RequestBody RegisterEntryRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(facade.registerEntry(id, request.quantity(), request.unitCost(), request.date(),
                request.note(), jwt.getSubject()));
    }

    @PostMapping("/{id}/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajusta o saldo ao valor contado no inventário, com o motivo (a diferença vira lançamento)")
    public StockMovementResponse adjust(@PathVariable Long id, @Valid @RequestBody AdjustStockRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(facade.adjustStock(id, request.countedBalance(), request.reason(), jwt.getSubject()));
    }

    @GetMapping("/{id}/movements")
    @Operation(summary = "Extrato do insumo, paginado (20 por página), do mais recente ao mais antigo")
    public Page<StockMovementResponse> movements(@PathVariable Long id,
            @ParameterObject @PageableDefault(size = 20, sort = { "occurredOn", "id" }, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return facade.listMovements(id, jwt.getSubject(), pageable).map(mapper::toResponse);
    }
}
