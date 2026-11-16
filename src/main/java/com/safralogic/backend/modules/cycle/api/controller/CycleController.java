package com.safralogic.backend.modules.cycle.api.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.cycle.api.dto.request.CreateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.request.ExpectedPriceRequest;
import com.safralogic.backend.modules.cycle.api.dto.request.RecordHarvestRequest;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResultResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Cycles", description = "Endpoints para gerenciamento de ciclos de cultura (safras) de um talhão")
public class CycleController {

        private final CycleModuleFacade cycleModuleFacade;
        private final CycleApiMapper cycleApiMapper;

        @PostMapping("/fields/{fieldId}/cycles")
        @Operation(summary = "Iniciar ciclo", description = "Corpo opcional: clientRequestId (reenvio idempotente: devolve a safra já criada, mesma resposta da primeira vez) e startedOn (dia em que a safra foi iniciada no campo; mais de 24 h no futuro é recusado). Inicia um novo ciclo de cultura para um talhão. O nome é gerado automaticamente a partir da cultura e data de início. Apenas um ciclo pode estar ativo por talhão.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Ciclo criado com sucesso", content = @Content(schema = @Schema(implementation = CycleResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Talhão não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "Já existe ciclo ativo para este talhão", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "422", description = "Talhão sem cultura definida", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<CycleResponse> createCycle(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId,
                        @RequestBody(required = false) @Valid CreateCycleRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("Recebida requisicao de criacao de ciclo: fieldId={}", fieldId);

                CreateCycleDomainRequest domainRequest = new CreateCycleDomainRequest(fieldId, jwt.getSubject(),
                                request == null ? null : request.clientRequestId(),
                                request == null ? null : request.startedOn());
                Cycle saved = cycleModuleFacade.createCycle(domainRequest, jwt.getSubject());
                CycleResponse response = cycleApiMapper.toResponse(saved);

                log.info("Ciclo criado: id={}, nome='{}'", saved.getId(), saved.getName());
                return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        @PutMapping("/cycles/{id}/finalize")
        @Operation(summary = "Finalizar ciclo", description = "Encerra o ciclo ativo. A data de colheita é preenchida automaticamente com a data atual.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Ciclo finalizado com sucesso", content = @Content(schema = @Schema(implementation = CycleResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Ciclo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "Ciclo já está encerrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<CycleResponse> finalizeCycle(
                        @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("Recebida requisicao de finalizacao de ciclo: id={}", id);

                Cycle completed = cycleModuleFacade.completeCycle(new CompleteCycleDomainRequest(id), jwt.getSubject());
                CycleResponse response = cycleApiMapper.toResponse(completed);

                log.info("Ciclo finalizado: id={}, endDate={}", id, completed.getEndDate());
                return ResponseEntity.ok(response);
        }

        @PutMapping("/cycles/{id}/harvest")
        @Operation(summary = "Lançar a colheita", description = "Grava as sacas do romaneio, a área colhida (sem ela, a do talhão) e o preço da saca (opcional). Só vale com a safra em andamento: a safra encerrada é só leitura. Repetir o pedido substitui a colheita anterior.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Colheita gravada", content = @Content(schema = @Schema(implementation = CycleResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Valor inválido ou área colhida maior que o talhão", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Ciclo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "422", description = "Safra encerrada: só leitura", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<CycleResponse> recordHarvest(
                        @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid RecordHarvestRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                Cycle saved = cycleModuleFacade.recordHarvest(new RecordHarvestDomainRequest(id, request.harvestedBags(),
                                request.harvestedAreaHectares(), request.salePricePerBag()), jwt.getSubject());
                return ResponseEntity.ok(cycleApiMapper.toResponse(saved));
        }

        @PatchMapping("/cycles/{id}/expected-price")
        @Operation(summary = "Informar o preço esperado da saca", description = "Grava, corrige ou apaga (valor nulo) o preço esperado da saca, em R$. Com ele a safra em andamento mostra o ponto de equilíbrio antes da colheita; o preço da colheita, quando lançado, vale mais que ele. Receita e lucro continuam só com a colheita. Só vale com a safra em andamento: a encerrada é só leitura.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Preço esperado gravado", content = @Content(schema = @Schema(implementation = CycleResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Preço zero, negativo ou com mais de 2 casas", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Ciclo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "A safra foi alterada por outra requisição", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "422", description = "Safra encerrada: só leitura", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<CycleResponse> changeExpectedSalePrice(
                        @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid ExpectedPriceRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                Cycle saved = cycleModuleFacade.changeExpectedSalePrice(id, request.expectedSalePricePerBag(), jwt.getSubject());
                return ResponseEntity.ok(cycleApiMapper.toResponse(saved));
        }

        @GetMapping("/cycles/{cycleId}")
        @Operation(summary = "Buscar ciclo por ID", description = "Retorna os dados de um ciclo de cultura pelo ID.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Ciclo encontrado", content = @Content(schema = @Schema(implementation = CycleResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Ciclo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<CycleResponse> findCycleById(
                        @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long cycleId,
                        @AuthenticationPrincipal Jwt jwt) {

                log.debug("Recebida requisicao de busca de ciclo: cycleId={}", cycleId);
                CycleResponse response = cycleApiMapper.toResponse(cycleModuleFacade.findById(cycleId, jwt.getSubject()));
                return ResponseEntity.ok(response);
        }

        @GetMapping("/fields/{fieldId}/cycles")
        @Operation(summary = "Histórico de ciclos", description = "Retorna todos os ciclos de cultura de um talhão, ordenados do mais recente para o mais antigo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Histórico retornado com sucesso"),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<List<CycleResponse>> listCyclesByField(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId,
                        @AuthenticationPrincipal Jwt jwt) {

                log.debug("Recebida requisicao de historico de ciclos: fieldId={}", fieldId);

                List<Cycle> cycles = cycleModuleFacade.listCyclesByField(fieldId, jwt.getSubject());
                List<CycleResponse> response = cycles.stream().map(cycleApiMapper::toResponse).toList();

                return ResponseEntity.ok(response);
        }

        @GetMapping("/cycles/{cycleId}/result")
        @Operation(summary = "Resultado da safra", description = "Custo total e por hectare, produtividade, custo por saca, receita bruta, lucro operacional, lucratividade e ponto de equilíbrio (Embrapa Soja, Circular Técnica 102). Cada número fica ausente quando falta o dado dele; operationsWithoutCost diz quantas operações estão sem custo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Resultado calculado", content = @Content(schema = @Schema(implementation = CycleResultResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Ciclo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<CycleResultResponse> findCycleResult(
                        @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long cycleId,
                        @AuthenticationPrincipal Jwt jwt) {
                return ResponseEntity.ok(cycleApiMapper.toResultResponse(cycleModuleFacade.findResult(cycleId, jwt.getSubject())));
        }

        @GetMapping("/fields/{fieldId}/cycles/results")
        @Operation(summary = "Comparativo entre safras", description = "O resultado de cada safra do talhão, da mais recente para a mais antiga. Sem paginação, como o histórico de ciclos: um talhão tem uma safra por estação.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Comparativo calculado"),
                        @ApiResponse(responseCode = "404", description = "Talhão não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<List<CycleResultResponse>> listCycleResultsByField(
                        @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId,
                        @AuthenticationPrincipal Jwt jwt) {
                return ResponseEntity.ok(cycleModuleFacade.listResultsByField(fieldId, jwt.getSubject()).stream()
                                .map(cycleApiMapper::toResultResponse).toList());
        }
}
