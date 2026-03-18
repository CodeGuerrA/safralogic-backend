package com.safralogic.backend.modules.cycle.api.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.cycle.api.dto.request.CreateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.request.UpdateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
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
@Tag(name = "Cycles", description = "Endpoints para gerenciamento de ciclos de cultura (safras) de um talhão")
public class CycleController {

    private final CycleModuleFacade cycleModuleFacade;
    private final CycleApiMapper cycleApiMapper;

    @PostMapping("/fields/{fieldId}/cycles")
    @Operation(summary = "Iniciar ciclo", description = "Inicia um novo ciclo de cultura para um talhão. A cultura é obtida automaticamente do talhão. Apenas um ciclo pode estar ativo por talhão.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ciclo criado com sucesso",
                    content = @Content(schema = @Schema(implementation = CycleResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe ciclo ativo para este talhão",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Talhão sem cultura definida",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CycleResponse> createCycle(
            @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId,
            @RequestBody @Valid CreateCycleRequest request) {

        log.info("Recebida requisicao de criacao de ciclo: fieldId={}", fieldId);

        CreateCycleDomainRequest domainRequest = new CreateCycleDomainRequest(
                fieldId, request.name(), request.startDate());

        Cycle saved = cycleModuleFacade.createCycle(domainRequest);
        CycleResponse response = cycleApiMapper.toResponse(saved);

        log.info("Ciclo criado com sucesso: id={}", saved.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/fields/{fieldId}/cycles")
    @Operation(summary = "Histórico de ciclos", description = "Retorna o histórico de ciclos de cultura de um talhão, ordenados do mais recente para o mais antigo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de ciclos retornada com sucesso"),
            @ApiResponse(responseCode = "500", description = "Erro interno do servidor",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<List<CycleResponse>> listCyclesByField(
            @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId) {

        log.debug("Recebida requisicao de listagem de ciclos: fieldId={}", fieldId);

        List<Cycle> cycles = cycleModuleFacade.listCyclesByField(fieldId);
        List<CycleResponse> response = cycles.stream().map(cycleApiMapper::toResponse).toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/cycles/{id}")
    @Operation(summary = "Buscar ciclo por ID", description = "Retorna os dados de um ciclo de cultura.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ciclo encontrado",
                    content = @Content(schema = @Schema(implementation = CycleResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ciclo não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CycleResponse> findCycleById(
            @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id) {

        log.debug("Recebida requisicao de busca de ciclo: id={}", id);

        Cycle cycle = cycleModuleFacade.findCycleById(id);
        return ResponseEntity.ok(cycleApiMapper.toResponse(cycle));
    }

    @PutMapping("/cycles/{id}")
    @Operation(summary = "Atualizar ou encerrar ciclo", description = "Atualiza dados do ciclo ou encerra-o (status=COMPLETED). Ao encerrar, a data de colheita é preenchida automaticamente com a data atual.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ciclo atualizado com sucesso",
                    content = @Content(schema = @Schema(implementation = CycleResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ciclo não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Ciclo já está encerrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CycleResponse> updateCycle(
            @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id,
            @RequestBody @Valid UpdateCycleRequest request) {

        log.info("Recebida requisicao de atualizacao de ciclo: id={}", id);

        UpdateCycleDomainRequest domainRequest = new UpdateCycleDomainRequest(
                id, request.name(), request.startDate(), request.status());

        Cycle updated = cycleModuleFacade.updateCycle(domainRequest);
        CycleResponse response = cycleApiMapper.toResponse(updated);

        log.info("Ciclo atualizado: id={}, status={}", id, updated.getStatus());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/cycles/{id}")
    @Operation(summary = "Remover ciclo", description = "Remove permanentemente um ciclo de cultura.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Ciclo removido com sucesso"),
            @ApiResponse(responseCode = "404", description = "Ciclo não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Void> deleteCycle(
            @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id) {

        log.info("Recebida requisicao de remocao de ciclo: id={}", id);
        cycleModuleFacade.deleteCycle(id);
        log.info("Ciclo removido: id={}", id);
        return ResponseEntity.noContent().build();
    }
}
