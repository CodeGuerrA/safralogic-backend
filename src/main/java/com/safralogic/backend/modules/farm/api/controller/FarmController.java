package com.safralogic.backend.modules.farm.api.controller;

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

import com.safralogic.backend.modules.farm.api.dto.request.CreateFarmRequest;
import com.safralogic.backend.modules.farm.api.dto.request.UpdateFarmRequest;
import com.safralogic.backend.modules.farm.api.dto.request.UpdateFarmLocationRequest;
import com.safralogic.backend.modules.farm.api.dto.response.FarmResponse;
import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapper;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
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
 * Controller responsável pelos endpoints de gerenciamento de fazendas.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/farms")
@RequiredArgsConstructor
@Tag(name = "Farms", description = "Endpoints para gerenciamento de fazendas de um produtor")
public class FarmController {

        private final FarmModuleFacade farmModuleFacade;
        private final FarmApiMapper farmApiMapper;

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Operation(summary = "Criar fazenda", description = "Cria uma nova fazenda associada a um produtor ativo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Fazenda criada com sucesso", content = @Content(schema = @Schema(implementation = FarmResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Produtor não encontrado ou inativo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FarmResponse> createFarm(
                        @RequestBody @Valid CreateFarmRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.info("Recebida requisicao de criacao de fazenda: producerId={}, userId={}", request.producerId(),
                                userId);

                CreateFarmDomainRequest domainRequest = new CreateFarmDomainRequest(
                                request.name(), request.city(), request.state(), request.producerId(),
                                userId, request.clientRequestId());

                Farm savedFarm = farmModuleFacade.createFarm(domainRequest);
                FarmResponse response = farmApiMapper.toResponse(savedFarm);

                log.info("Fazenda criada com sucesso: id={}", savedFarm.getId());
                return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        @GetMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Buscar fazenda por ID", description = "Retorna os dados de uma fazenda. Retorna 404 se a fazenda não existir ou se o produtor associado estiver inativo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Fazenda encontrada", content = @Content(schema = @Schema(implementation = FarmResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Fazenda ou produtor não encontrado/inativo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FarmResponse> findFarmById(
                        @Parameter(description = "ID da fazenda", example = "1", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.debug("Recebida requisicao de busca de fazenda: id={}, userId={}", id, userId);

                Farm farm = farmModuleFacade.findFarmWithFieldCount(id, userId);
                FarmResponse response = farmApiMapper.toResponse(farm);

                log.debug("Fazenda encontrada: id={}", id);
                return ResponseEntity.ok(response);
        }

        @GetMapping
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar fazendas por produtor", description = """
                        Lista todas as fazendas ativas de um produtor. Retorna 404 se o produtor estiver inativo.

                        **Parâmetros de paginação disponíveis:**
                        - `page` — número da página (começa em **0**). Ex: `page=0`
                        - `size` — quantidade de registros por página (padrão: **10**). Ex: `size=20`
                        - `sort` — campo e direção de ordenação. Ex: `sort=name,asc` ou `sort=name,desc`

                        **Exemplos de chamada:**
                        - Primeira página, produtor 1: `GET /api/v1/farms?producerId=1&page=0&size=10`
                        - Segunda página, 5 por página, ordenado por nome: `GET /api/v1/farms?producerId=1&page=1&size=5&sort=name,asc`
                        """)
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Lista de fazendas retornada com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Produtor não encontrado ou inativo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Page<FarmResponse>> listFarms(
                        @Parameter(description = "ID do produtor", example = "1", required = true) @RequestParam(required = false) Long producerId,
                        @ParameterObject @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.debug("Recebida requisicao de listagem de fazendas: producerId={}, userId={}, page={}, size={}",
                                producerId, userId, pageable.getPageNumber(), pageable.getPageSize());

                Page<Farm> farmsPage = farmModuleFacade.listFarms(producerId, userId,
                                pageable);
                Page<FarmResponse> responsePage = farmsPage.map(farmApiMapper::toResponse);

                log.debug("Fazendas listadas: producerId={}, total={}", producerId, farmsPage.getTotalElements());
                return ResponseEntity.ok(responsePage);
        }

        @PutMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar fazenda", description = "Atualiza os dados de uma fazenda existente.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Fazenda atualizada com sucesso", content = @Content(schema = @Schema(implementation = FarmResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Fazenda ou produtor não encontrado/inativo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FarmResponse> updateFarm(
                        @Parameter(description = "ID da fazenda", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateFarmRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.info("Recebida requisicao de atualizacao de fazenda: id={}, userId={}", id,
                                userId);

                UpdateFarmDomainRequest domainRequest = new UpdateFarmDomainRequest(
                                id, request.name(), request.city(), request.state(), userId);

                Farm updatedFarm = farmModuleFacade.updateFarm(domainRequest);
                FarmResponse response = farmApiMapper.toResponse(updatedFarm);

                log.info("Fazenda atualizada com sucesso: id={}", id);
                return ResponseEntity.ok(response);
        }


        @PatchMapping("/{id}/location")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar localização da fazenda", description = "Grava a coordenada geográfica (WGS 84) da fazenda. Usada pelo módulo de clima para consultar a previsão do ponto real, em vez do centro do município.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Localização atualizada com sucesso", content = @Content(schema = @Schema(implementation = FarmResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Coordenada inválida ou fora da faixa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Fazenda não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FarmResponse> updateFarmLocation(
                        @Parameter(description = "ID da fazenda", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateFarmLocationRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                // A coordenada não vai para o log: dado sensível de propriedade rural.
                log.info("Recebida requisicao de atualizacao de localizacao: id={}, userId={}", id, userId);

                UpdateFarmLocationDomainRequest domainRequest = new UpdateFarmLocationDomainRequest(
                                id, request.latitude(), request.longitude(), userId);

                Farm updatedFarm = farmModuleFacade.updateFarmLocation(domainRequest);
                FarmResponse response = farmApiMapper.toResponse(updatedFarm);

                log.info("Localizacao da fazenda atualizada com sucesso: id={}", id);
                return ResponseEntity.ok(response);
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar fazenda", description = "Realiza o soft delete de uma fazenda, desativando-a no sistema.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Fazenda deletada com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Fazenda não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> deleteFarm(
                        @Parameter(description = "ID da fazenda", example = "1", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                log.info("Recebida requisicao de soft delete de fazenda: id={}, userId={}", id,
                                userId);

                farmModuleFacade.deleteFarm(id, userId);

                log.info("Fazenda desativada com sucesso: id={}", id);
                return ResponseEntity.noContent().build();
        }
}
