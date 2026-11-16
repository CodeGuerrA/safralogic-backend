package com.safralogic.backend.modules.operation.api.controller;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.FinalizeOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.RescheduleOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.UpdateOperationCostRequest;
import com.safralogic.backend.modules.operation.api.dto.request.UpdateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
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
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Operations", description = "Endpoints para gerenciamento de operações em um talhão")
public class OperationController {

        private final OperationModuleFacade facade;
        private final OperationApiMapper mapper;

        /** RFC 9745: data estruturada ("@" + segundos Unix) desde quando finalizar sem corpo é obsoleto (2026-11-16). */
        private static final String LEGACY_FINALIZE_DEPRECATION = "@1794787200";

        @PostMapping("/operations")
        @Operation(summary = "Criar operação", description = "Cria uma nova operação planejada ou realizada para um talhão. Com clientRequestId, o reenvio não duplica: devolve 200 com a operação já criada.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Operation created successfully", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "200", description = "clientRequestId já usado por este usuário: devolve a operação existente, sem criar outra", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "409", description = "clientRequestId já usado por operação de outro talhão ou já excluída", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Field not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<OperationResponse> create(
                        @Valid @RequestBody CreateOperationRequest request,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=create, fieldId={}, userId={}", request.fieldId(),
                                userId);
                CreateOperationResult result = facade.createOperation(mapper.toDomainRequest(request, userId));
                OperationResponse response = mapper.toResponse(result.operation());
                if (!result.created()) {
                        log.info("context=OperationController, action=create, replay=true, id={}", result.operation().getId());
                        return ResponseEntity.ok(response);
                }
                return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        @GetMapping("/operations/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Busca operação por ID", description = "Retorna os detalhes completos de uma operação. Retorna 404 se ela não existir.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operation found", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse findById(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=findById, id={}, userId={}", id, userId);
                return mapper.toResponse(facade.findOperationById(id, userId));
        }

        @GetMapping("/cycles/{cycleId}/operations")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar operações do ciclo", description = "Lista paginada de operações de um ciclo de cultura. Com `withoutCost=true`, só as operações ativas ainda sem custo, da mais recente à mais antiga (data, hora e id decrescentes; o `sort` do pedido é ignorado).")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Lista retornada"),
                        @ApiResponse(responseCode = "404", description = "Ciclo não encontrado (ou de outro usuário)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public Page<OperationResponse> listByCycle(
                        @Parameter(description = "ID do ciclo", required = true) @PathVariable Long cycleId,
                        @Parameter(description = "Só as operações sem custo lançado (padrão: false, todas)") @RequestParam(defaultValue = "false") boolean withoutCost,
                        @ParameterObject @PageableDefault(size = 1000, sort = "date", direction = Sort.Direction.DESC) Pageable pageable,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("context=OperationController, action=listByCycle, cycleId={}, withoutCost={}", cycleId, withoutCost);
                return (withoutCost
                                ? facade.listWithoutCostByCycle(cycleId, pageable, jwt.getSubject())
                                : facade.listByCycle(cycleId, pageable, jwt.getSubject())).map(mapper::toResponse);
        }

        @GetMapping("/operations")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar operações por talhão ou produtor", description = """
                        Lista as operações de forma paginada. Com `fieldId`, retorna as da safra ativa do talhão (talhão sem safra ativa devolve lista vazia).
                        Se o `fieldId` não for informado, retorna todas as operações de todos os talhões associados ao usuário logado.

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
                        @Parameter(description = "ID do talhão (Opcional)") @RequestParam(required = false) Long fieldId,
                        @ParameterObject @PageableDefault(size = 10, sort = "date", direction = Sort.Direction.DESC) Pageable pageable,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=listByField, fieldId={}, userId={}", fieldId, userId);
                return facade.listOperationsByField(fieldId, userId, pageable).map(mapper::toResponse);
        }

        @PutMapping("/operations/{id}")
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
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=update, id={}, userId={}", id, userId);
                return mapper.toResponse(
                                facade.updateOperation(mapper.toDomainRequest(id, request, userId)));
        }

        /*
         * PATCH e não PUT: reagendar altera só quando a operação acontece. Pelo PUT o
         * cliente teria de reenviar o objeto inteiro, e um campo esquecido no caminho
         * seria apagado — risco real para quem arrasta a operação no calendário e não
         * tem em mãos produto, dosagem e afins.
         */
        @PatchMapping("/operations/{id}/reschedule")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Reagendar operação", description = "Altera apenas a data e a hora da operação, preservando os demais dados.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operation rescheduled", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse reschedule(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @Valid @RequestBody RescheduleOperationRequest request,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=reschedule, id={}, userId={}", id, userId);
                return mapper.toResponse(
                                facade.rescheduleOperation(id, userId, request.date(), request.time()));
        }

        /*
         * PATCH em /cost: corrige só o custo, em operação pendente ou finalizada, sem reabrir (reabrir estorna o
         * estoque do insumo). O dono vem do token, nunca do corpo.
         */
        @PatchMapping("/operations/{id}/cost")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Corrigir o custo da operação", description = "Troca só o custo (R$, 0 ou mais, até 10 dígitos inteiros e 2 casas; null deixa sem custo), em operação pendente ou finalizada, sem reabri-la e sem mexer no estoque. Safra encerrada não aceita (422).")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Cost updated", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Invalid cost", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found (or from another user)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "422", description = "Cycle already completed: the cost no longer changes", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse updateCost(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @Valid @RequestBody UpdateOperationCostRequest request,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=updateCost, id={}, userId={}", id, userId);
                return mapper.toResponse(facade.updateCost(id, request.cost(), userId));
        }

        @PutMapping("/operations/{id}/finalize")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Finalizar operação", description = "Marca a operação como COMPLETED guardando o relato obrigatório do que foi feito (completionNotes, até 2000 caracteres), sem alterar seus demais dados. Corpo presente exige o relato. Sem corpo (app do celular ainda sem o passo do relato) finaliza sem relato e a resposta traz o cabeçalho Deprecation. Operação já finalizada: a retentativa sem corpo ou com o mesmo relato devolve 200 sem mudar nada; relato diferente devolve 409 (reabra para mudar). Refinalizar uma operação reaberta substitui o relato.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operation finalized", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Body present with completionNotes missing, blank or over 2000 characters", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "Operation already finalized with a different completionNotes (reopen first)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse completeOperation(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @Valid @RequestBody(required = false) FinalizeOperationRequest request,
                        @AuthenticationPrincipal Jwt jwt,
                        HttpServletResponse response) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=completeOperation, id={}, userId={}", id, userId);
                if (request == null) {
                        // Cliente antigo (app do celular): finaliza sem relato, mas avisa que o corpo vai passar a ser exigido.
                        log.info("context=OperationController, action=completeOperation, id={}, userId={}, deprecated=finalize-without-body", id, userId);
                        response.setHeader("Deprecation", LEGACY_FINALIZE_DEPRECATION);
                        return mapper.toResponse(facade.finalizeOperation(id, userId, null));
                }
                return mapper.toResponse(facade.finalizeOperation(id, userId, request.completionNotes()));
        }

        @PutMapping("/operations/{id}/reopen")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Reabrir operação", description = "Volta uma operação COMPLETED para PENDING, para ser corrigida e finalizada de novo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operation reopened", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Operation is not completed", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse reopenOperation(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=reopenOperation, id={}, userId={}", id, userId);
                return mapper.toResponse(facade.reopenOperation(id, userId));
        }

        @PostMapping("/operations/{id}/restore")
        @Operation(summary = "Restaurar operação excluída", description = "Desfaz a exclusão de uma operação (o talhão precisa estar ativo). Só o dono alcança a operação. Idempotente: restaurar uma operação que já está ativa devolve 200 com ela.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Operação restaurada (ou já estava ativa)", content = @Content(schema = @Schema(implementation = OperationResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Operação não encontrada entre as excluídas deste usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public OperationResponse restore(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=restore, id={}, userId={}", id, userId);
                return mapper.toResponse(facade.restoreOperation(id, userId));
        }

        @DeleteMapping("/operations/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar operação", description = "Deleta uma operação fisicamente por ID")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Operation deleted successfully"),
                        @ApiResponse(responseCode = "404", description = "Operation not found", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public void delete(
                        @Parameter(description = "ID da operação", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {
                String userId = jwt.getSubject();
                log.info("context=OperationController, action=delete, id={}, userId={}", id, userId);
                facade.deleteOperation(id, userId);
        }
}
