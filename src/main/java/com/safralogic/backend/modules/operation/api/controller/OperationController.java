package com.safralogic.backend.modules.operation.api.controller;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.UpdateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/operations")
@RequiredArgsConstructor
@Tag(name = "Operations", description = "Endpoints para gerenciamento de operações em um talhão")
public class OperationController {

        private final OperationModuleFacade facade;
        private final OperationApiMapper mapper;

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Operation(summary = "Criar operação", description = "Cria uma nova operação planejada ou realizada para um talhão.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Operation created successfully", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Field not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse create(
                        @Valid @RequestBody CreateOperationRequest request,
                        Authentication authentication) {
                String userId = authentication.getName();
                log.info("context=OperationController, action=create, fieldId={}, userId={}", request.fieldId(),
                                userId);
                com.safralogic.backend.modules.operation.domain.entity.Operation operation = facade
                                .createOperation(mapper.toDomainRequest(request, userId));
                return mapper.toResponse(operation);
        }

        @GetMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Busca operação por ID", description = "Retorna os detalhes completos de uma operação. Retorna 404 se ela não existir.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operation found", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse findById(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        Authentication authentication) {
                String userId = authentication.getName();
                log.info("context=OperationController, action=findById, id={}, userId={}", id, userId);
                return mapper.toResponse(facade.findOperationById(id, userId));
        }

        @GetMapping
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar operações por talhão", description = """
                        Lista todas as operações associadas a um talhão de forma paginada.

                        **Parâmetros de paginação disponíveis:**
                        - `page` — número da página (começa em **0**).
                        - `size` — quantidade de registros por página (padrão: **10**).
                        - `sort` — campo e direção de ordenação. Ex: `sort=date,desc`
                        """)
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operations listed successfully"),
                        @ApiResponse(responseCode = "404", description = "Field not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public Page<OperationResponse> listByField(
                        @Parameter(description = "ID do talhão", required = true) @RequestParam Long fieldId,
                        @ParameterObject @PageableDefault(size = 10, sort = "date", direction = Sort.Direction.DESC) Pageable pageable,
                        Authentication authentication) {
                String userId = authentication.getName();
                log.info("context=OperationController, action=listByField, fieldId={}, userId={}", fieldId, userId);
                return facade.listOperationsByField(fieldId, userId, pageable).map(mapper::toResponse);
        }

        @PutMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar operação", description = "Atualiza os dados de uma operação existente.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operation updated successfully", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse update(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @Valid @RequestBody UpdateOperationRequest request,
                        Authentication authentication) {
                String userId = authentication.getName();
                log.info("context=OperationController, action=update, id={}, userId={}", id, userId);
                com.safralogic.backend.modules.operation.domain.entity.Operation operation = facade
                                .updateOperation(mapper.toDomainRequest(id, request, userId));
                return mapper.toResponse(operation);
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar operação", description = "Deleta uma operação fisicamente por ID")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Operation deleted successfully"),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public void delete(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        Authentication authentication) {
                String userId = authentication.getName();
                log.info("context=OperationController, action=delete, id={}, userId={}", id, userId);
                facade.deleteOperation(id, userId);
        }
}
