package com.safralogic.backend.modules.inventory.api.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.inventory.api.dto.request.ReplaceOperationInputsRequest;
import com.safralogic.backend.modules.inventory.api.dto.response.OperationInputResponse;
import com.safralogic.backend.modules.inventory.api.mapper.InventoryApiMapper;
import com.safralogic.backend.modules.inventory.application.facade.InventoryModuleFacade;
import com.safralogic.backend.modules.inventory.application.service.ReplaceOperationInputsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Insumos usados numa operação: rota própria, para o contrato da operação seguir como está. */
@RestController
@RequestMapping("/api/v1/operations/{operationId}/inputs")
@RequiredArgsConstructor
@Tag(name = "Inventory", description = "Estoque de insumos por fazenda, com extrato de lançamentos")
public class OperationInputController {

    private final InventoryModuleFacade facade;
    private final InventoryApiMapper mapper;

    @GetMapping
    @Operation(summary = "Insumos da operação, com saldo, o que falta e o custo (o que vai baixar ao finalizar)")
    public List<OperationInputResponse> list(@PathVariable Long operationId, @AuthenticationPrincipal Jwt jwt) {
        return facade.listOperationInputs(operationId, jwt.getSubject()).stream().map(mapper::toResponse).toList();
    }

    @PutMapping
    @Operation(summary = "Troca a lista de insumos da operação pendente; finalizada responde 400")
    public List<OperationInputResponse> replace(@PathVariable Long operationId,
            @Valid @RequestBody ReplaceOperationInputsRequest request, @AuthenticationPrincipal Jwt jwt) {
        List<ReplaceOperationInputsService.Line> lines = request.inputs().stream()
                .map(line -> new ReplaceOperationInputsService.Line(line.itemId(), line.quantity())).toList();
        return facade.replaceOperationInputs(operationId, lines, jwt.getSubject()).stream().map(mapper::toResponse)
                .toList();
    }
}
