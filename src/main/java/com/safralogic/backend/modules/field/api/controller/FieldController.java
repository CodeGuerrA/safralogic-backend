package com.safralogic.backend.modules.field.api.controller;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.field.api.dto.request.CreateFieldRequest;
import com.safralogic.backend.modules.field.api.dto.request.UpdateFieldRequest;
import com.safralogic.backend.modules.field.api.dto.response.FieldResponse;
import com.safralogic.backend.modules.field.api.mapper.FieldApiMapper;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.UpdateFieldDomainRequest;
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
                        Authentication authentication) {

                String userId = ((JwtAuthenticationToken) authentication).getToken().getSubject();

                log.info("Recebida requisicao de criacao de talhao: farmId={}, userId={}", request.farmId(),
                                authentication.getName());

                CreateFieldDomainRequest domainRequest = new CreateFieldDomainRequest(
                                request.farmId(),
                                request.identification(),
                                request.area(),
                                request.currentCrop(),
                                request.soilType(),
                                userId);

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
                        Authentication authentication) {

                String userId = ((JwtAuthenticationToken) authentication).getToken().getSubject();

                log.debug("Recebida requisicao de busca de talhao: id={}, userId={}", id, authentication.getName());

                Field field = fieldModuleFacade.findFieldById(id, userId);
                FieldResponse response = fieldApiMapper.toResponse(field);

                log.debug("Talhao encontrado: id={}", id);
                return ResponseEntity.ok(response);
        }

        @GetMapping
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar talhões por fazenda", description = """
                        Lista todos os talhões ativos associados a uma fazenda. Retorna 404 apenas se a fazenda em questão for inválida.

                        **Parâmetros de paginação disponíveis:**
                        - `page` — número da página (começa em **0**). Ex: `page=0`
                        - `size` — quantidade de registros por página (padrão: **10**). Ex: `size=20`
                        - `sort` — campo e direção de ordenação. Ex: `sort=identification,asc` ou `sort=area,desc`

                        **Exemplos de chamada:**
                        - Primeira página, fazenda 1: `GET /api/v1/fields?farmId=1&page=0&size=10`
                        - Segunda página, 5 por página, ordenado por identificação: `GET /api/v1/fields?farmId=1&page=1&size=5&sort=identification,asc`
                        """)
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Lista de talhões retornada com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Fazenda não encontrada ou inativa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Page<FieldResponse>> listFieldsByFarm(
                        @Parameter(description = "ID da fazenda", example = "1", required = true) @RequestParam Long farmId,
                        @ParameterObject @PageableDefault(size = 10, sort = "identification", direction = Sort.Direction.ASC) Pageable pageable,
                        Authentication authentication) {

                String userId = ((JwtAuthenticationToken) authentication).getToken().getSubject();

                log.debug("Recebida requisicao de listagem de talhoes: farmId={}, userId={}, page={}, size={}",
                                farmId, authentication.getName(), pageable.getPageNumber(), pageable.getPageSize());

                Page<Field> fieldsPage = fieldModuleFacade.listFieldsByFarm(farmId, userId, pageable);
                Page<FieldResponse> responsePage = fieldsPage.map(fieldApiMapper::toResponse);

                log.debug("Talhoes listados: farmId={}, total={}", farmId, fieldsPage.getTotalElements());
                return ResponseEntity.ok(responsePage);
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
                        Authentication authentication) {

                String userId = ((JwtAuthenticationToken) authentication).getToken().getSubject();

                log.info("Recebida requisicao de atualizacao de talhao: id={}, userId={}", id,
                                authentication.getName());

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
                        Authentication authentication) {

                String userId = ((JwtAuthenticationToken) authentication).getToken().getSubject();

                log.info("Recebida requisicao de soft delete de talhao: id={}, userId={}", id,
                                authentication.getName());

                fieldModuleFacade.deleteField(id, userId);

                log.info("Talhao desativado com sucesso: id={}", id);
                return ResponseEntity.noContent().build();
        }
}
