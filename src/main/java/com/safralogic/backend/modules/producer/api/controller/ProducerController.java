package com.safralogic.backend.modules.producer.api.controller;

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

import com.safralogic.backend.modules.producer.api.dto.request.CreateProducerRequest;
import com.safralogic.backend.modules.producer.api.dto.request.UpdateProducerRequest;
import com.safralogic.backend.modules.producer.api.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.api.mapper.ProducerApiMapper;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.application.validator.DocumentUtils;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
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
 * Controller responsável pelos endpoints de gerenciamento de produtores.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/producers")
@RequiredArgsConstructor
@Tag(name = "Producers", description = "Endpoints para gerenciamento de produtores")
public class ProducerController {

        private final ProducerModuleFacade producerModuleFacade;
        private final ProducerApiMapper producerApiMapper;

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Operation(summary = "Criar produtor", description = "Cria um novo produtor no sistema.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Produtor criado com sucesso", content = @Content(schema = @Schema(implementation = ProducerResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<ProducerResponse> createProducer(
                        @RequestBody @Valid CreateProducerRequest request,
                        Authentication authentication) {

                JwtAuthenticationToken jwtAuth = (JwtAuthenticationToken) authentication;
                String userId = jwtAuth.getToken().getSubject(); // O UUID para o banco de dados

                log.info("Recebida requisicao de criacao de produtor para o usuário {} (ID: {})",
                                authentication.getName(), userId);

                CreateProducerDomainRequest domainRequest = new CreateProducerDomainRequest(
                                request.name(), request.email(),
                                request.whatsapp(),
                                DocumentUtils.resolveDocument(request.cpf(), request.cnpj()),
                                DocumentUtils.resolveDocumentType(request.cpf(), request.cnpj()),
                                userId);

                Producer savedProducer = producerModuleFacade.createProducer(domainRequest);
                ProducerResponse response = producerApiMapper.toResponse(savedProducer);

                log.info("Produtor criado com sucesso: id={}", savedProducer.getId());
                return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        @GetMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Buscar produtor por ID", description = "Retorna os dados de um produtor a partir do seu ID.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Produtor encontrado", content = @Content(schema = @Schema(implementation = ProducerResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Produtor não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<ProducerResponse> findProducerById(
                        @Parameter(description = "ID do produtor", example = "1", required = true) @PathVariable Long id,
                        Authentication authentication) {

                JwtAuthenticationToken jwtAuth = (JwtAuthenticationToken) authentication;
                String userId = jwtAuth.getToken().getSubject();

                log.info("Recebida requisicao de busca de produtor: id={}, usuario={}", id, authentication.getName());

                Producer producer = producerModuleFacade.findProducerById(id, userId);
                ProducerResponse response = producerApiMapper.toResponse(producer);

                log.info("Produtor encontrado: id={}", id);
                return ResponseEntity.ok(response);
        }

        @GetMapping
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Listar produtores", description = """
                        Lista todos os produtores ativos com paginação.

                        **Parâmetros de paginação disponíveis:**
                        - `page` — número da página (começa em **0**). Ex: `page=0`
                        - `size` — quantidade de registros por página (padrão: **10**). Ex: `size=20`
                        - `sort` — campo e direção de ordenação. Ex: `sort=name,asc` ou `sort=name,desc`

                        **Exemplos de chamada:**
                        - Primeira página com 10 resultados: `GET /api/v1/producers?page=0&size=10`
                        - Segunda página, 5 por página, ordenado por nome: `GET /api/v1/producers?page=1&size=5&sort=name,asc`
                        """)
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Lista de produtores retornada com sucesso"),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Page<ProducerResponse>> listProducers(
                        @ParameterObject @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable,
                        Authentication authentication) {

                JwtAuthenticationToken jwtAuth = (JwtAuthenticationToken) authentication;
                String userId = jwtAuth.getToken().getSubject();

                log.info("Recebida requisicao de listagem de produtores para o usuário {}: page={}, size={}",
                                authentication.getName(), pageable.getPageNumber(), pageable.getPageSize());

                Page<Producer> producersPage = producerModuleFacade.listProducers(userId, pageable);
                Page<ProducerResponse> responsePage = producersPage.map(producerApiMapper::toResponse);

                log.info("Produtores listados: total={}", producersPage.getTotalElements());
                return ResponseEntity.ok(responsePage);
        }

        @PutMapping("/{id}")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar produtor", description = "Atualiza os dados de um produtor existente.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Produtor atualizado com sucesso", content = @Content(schema = @Schema(implementation = ProducerResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Produtor não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<ProducerResponse> updateProducer(
                        @Parameter(description = "ID do produtor", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateProducerRequest request,
                        Authentication authentication) {

                log.info("Recebida requisicao de atualizacao de produtor: id={}, userId={}", id,
                                authentication.getName());

                UpdateProducerDomainRequest domainRequest = new UpdateProducerDomainRequest(
                                id, request.name(), request.email(),
                                request.whatsapp(),
                                DocumentUtils.resolveDocument(request.cpf(), request.cnpj()),
                                DocumentUtils.resolveDocumentType(request.cpf(), request.cnpj()),
                                authentication.getName());

                Producer updatedProducer = producerModuleFacade.updateProducer(domainRequest);

                ProducerResponse response = producerApiMapper.toResponse(updatedProducer);

                log.info("Produtor atualizado com sucesso: id={}", id);
                return ResponseEntity.ok(response);
        }

        @GetMapping("/search")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Buscar produtores", description = """
                        Busca produtores por nome ou documento (CPF/CNPJ) para uso na barra de pesquisa.

                        **Exemplos de chamada:**
                        - Por nome: `GET /api/v1/producers/search?query=João&page=0&size=10`
                        - Por documento: `GET /api/v1/producers/search?query=123.456&page=0&size=10`
                        """)
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Resultados da busca retornados com sucesso"),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Page<ProducerResponse>> searchProducers(
                        @Parameter(description = "Termo de busca (nome ou documento)", required = true) @RequestParam String query,
                        @ParameterObject @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable,
                        Authentication authentication) {

                log.info("Recebida requisicao de busca de produtores para o usuário {}: query='{}'",
                                authentication.getName(), query);

                Page<Producer> producersPage = producerModuleFacade.searchProducers(authentication.getName(), query,
                                pageable);
                Page<ProducerResponse> responsePage = producersPage.map(producerApiMapper::toResponse);

                log.info("Busca de produtores concluida: query='{}', total={}", query,
                                producersPage.getTotalElements());
                return ResponseEntity.ok(responsePage);
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar produtor", description = "Realiza o soft delete de um produtor, desativando-o no sistema.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Produtor deletado com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Produtor não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> deleteProducer(
                        @Parameter(description = "ID do produtor", example = "1", required = true) @PathVariable Long id,
                        Authentication authentication) {

                log.info("Recebida requisicao de soft delete de produtor: id={}, userId={}", id,
                                authentication.getName());

                producerModuleFacade.deleteProducer(id, authentication.getName());

                log.info("Produtor desativado com sucesso: id={}", id);
                return ResponseEntity.noContent().build();
        }
}
