package com.safralogic.backend.modules.field.api.controller;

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

import com.safralogic.backend.modules.field.api.dto.request.CreateFieldRequest;
import com.safralogic.backend.modules.field.api.dto.request.UpdateFieldLocationRequest;
import com.safralogic.backend.modules.field.api.dto.request.UpdateFieldRequest;
import com.safralogic.backend.modules.field.api.dto.response.FieldResponse;
import com.safralogic.backend.modules.field.api.mapper.FieldApiMapper;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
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

/**
 * Controller responsável pelos endpoints de gerenciamento de talhões (fields).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/fields")
@RequiredArgsConstructor
@Tag(name = "Fields", description = "Endpoints para gerenciamento de talhões de uma fazenda")
public class FieldController {

        private final FieldModuleFacade fieldModuleFacade;
        private final FieldApiMapper fieldApiMapper;

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Operation(summary = "Criar talhão", description = "Cria um novo talhão (field) associado a uma fazenda ativa. Retorna 404 se a fazenda não for encontrada ou se o produtor associado estiver inativo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Talhão criado com sucesso", content = @Content(schema = @Schema(implementation = FieldResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Fazenda não encontrada ou inativa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FieldResponse> createField(
                        @RequestBody @Valid CreateFieldRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.info("Recebida requisicao de criacao de talhao: farmId={}, userId={}", request.farmId(),
                                userId);

                CreateFieldDomainRequest domainRequest = new CreateFieldDomainRequest(
                                request.farmId(),
                                request.identification(),
                                request.area(),
                                request.currentCrop(),
                                request.soilType(),
                                userId,
                                request.clientRequestId());

                Field savedField = fieldModuleFacade.createField(domainRequest);
                FieldResponse response = fieldApiMapper.toResponse(savedField);

                log.info("Talhao criado com sucesso: id={}", savedField.getId());
                return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        @GetMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Buscar talhão por ID", description = "Retorna os dados de um talhão. Retorna 404 se o talhão, ou a fazenda associada estiverem inativos.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Talhão encontrado", content = @Content(schema = @Schema(implementation = FieldResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Talhão/Fazenda não encontrados ou inativos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FieldResponse> findFieldById(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.debug("Recebida requisicao de busca de talhao: id={}, userId={}", id, userId);

                Field field = fieldModuleFacade.findFieldById(id, userId);
                FieldResponse response = fieldApiMapper.toResponse(field);

                log.debug("Talhao encontrado: id={}", id);
                return ResponseEntity.ok(response);
        }

        @GetMapping
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar talhões", description = """
                        Lista os talhões ativos. Pode ser filtrado por fazenda ou listar todos os do usuário.
                        Retorna 404 se um `farmId` for fornecido e a fazenda for inválida/não pertencer ao usuário.

                        **Parâmetros de paginação disponíveis:**
                        - `page` — número da página (começa em **0**). Ex: `page=0`
                        - `size` — quantidade de registros por página (padrão: **10**). Ex: `size=20`
                        - `sort` — campo e direção de ordenação. Ex: `sort=identification,asc` ou `sort=area,desc`

                        **Exemplos de chamada:**
                        - Todos os talhões do usuário: `GET /api/v1/fields`
                        - Talhões da fazenda 1: `GET /api/v1/fields?farmId=1`
                        """)
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Lista de talhões retornada com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Fazenda não encontrada ou inativa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Page<FieldResponse>> listFields(
                        @Parameter(description = "ID da fazenda (opcional)", example = "1") @RequestParam(required = false) Long farmId,
                        @ParameterObject @PageableDefault(size = 10, sort = "identification", direction = Sort.Direction.ASC) Pageable pageable,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.debug("Recebida requisicao de listagem de talhoes: farmId={}, userId={}, page={}, size={}",
                                farmId, userId, pageable.getPageNumber(), pageable.getPageSize());

                Page<Field> fieldsPage = fieldModuleFacade.listFields(farmId, userId, pageable);
                Page<FieldResponse> responsePage = fieldsPage.map(fieldApiMapper::toResponse);

                log.debug("Talhoes listados: farmId={}, userId={}, total={}", farmId, userId,
                                fieldsPage.getTotalElements());
                return ResponseEntity.ok(responsePage);
        }

        @PatchMapping("/{id}/location")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Marcar o ponto do talhão", description = "Grava a coordenada (WGS 84) do talhão. O módulo de NDVI usa esse ponto para ler o índice de vegetação por satélite.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Ponto gravado", content = @Content(schema = @Schema(implementation = FieldResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Coordenada inválida ou fora da faixa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Talhão não encontrado (ou de outra conta)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FieldResponse> updateFieldLocation(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateFieldLocationRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();
                // A coordenada não vai para o log: dado sensível de propriedade rural.
                log.info("Recebida requisicao de localizacao de talhao: id={}, userId={}", id, userId);

                Field updated = fieldModuleFacade.updateFieldLocation(
                                new UpdateFieldLocationDomainRequest(id, request.latitude(), request.longitude(), userId));
                return ResponseEntity.ok(fieldApiMapper.toResponse(updated));
        }

        @PutMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar talhão", description = "Atualiza os dados de um talhão existente.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Talhão atualizado com sucesso", content = @Content(schema = @Schema(implementation = FieldResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Talhão/Fazenda não encontrados ou inativos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FieldResponse> updateField(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateFieldRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.info("Recebida requisicao de atualizacao de talhao: id={}, userId={}", id,
                                userId);

                UpdateFieldDomainRequest domainRequest = new UpdateFieldDomainRequest(
                                id,
                                request.identification(),
                                request.area(),
                                request.currentCrop(),
                                request.soilType(),
                                userId);

                Field updatedField = fieldModuleFacade.updateField(domainRequest);
                FieldResponse response = fieldApiMapper.toResponse(updatedField);

                log.info("Talhao atualizado com sucesso: id={}", id);
                return ResponseEntity.ok(response);
        }

        @PostMapping("/{id}/restore")
        @Operation(summary = "Restaurar talhão excluído", description = "Desfaz a exclusão de um talhão (a fazenda precisa estar ativa). Só o dono alcança o talhão; as operações excluídas junto não voltam sozinhas. Idempotente: restaurar um talhão que já está ativo devolve 200 com ele.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Talhão restaurado (ou já estava ativo)", content = @Content(schema = @Schema(implementation = FieldResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Talhão não encontrado entre os excluídos deste usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FieldResponse> restoreField(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("Recebida requisicao de restauracao de talhao: id={}, userId={}", id, jwt.getSubject());
                return ResponseEntity.ok(fieldApiMapper.toResponse(fieldModuleFacade.restoreField(id, jwt.getSubject())));
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar talhão", description = "Realiza o soft delete de um talhão, desativando-o no sistema.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Talhão deletado com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Talhão/Fazenda indisponível/não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> deleteField(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.info("Recebida requisicao de soft delete de talhao: id={}, userId={}", id,
                                userId);

                fieldModuleFacade.deleteField(id, userId);

                log.info("Talhao desativado com sucesso: id={}", id);
                return ResponseEntity.noContent().build();
        }
}
