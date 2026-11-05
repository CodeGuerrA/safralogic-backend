package com.safralogic.backend.modules.agrocalculator.api.controller;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.safralogic.backend.modules.agrocalculator.api.dto.request.AluminumCalciumMagnesiumLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.Boletim100GypsumRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.GypsumRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.LimingRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SmpLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SoilSampleRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilCalculationResponse;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.application.service.DeleteSoilCalculationService;
import com.safralogic.backend.modules.agrocalculator.application.service.ListSoilCalculationsService;
import com.safralogic.backend.modules.agrocalculator.application.service.SaveSoilCalculationService;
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
 * Histórico de cálculos do talhão. O resultado gravado é sempre o que o
 * servidor calcula a partir da entrada enviada - o cliente não escolhe a dose.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Agro Calculations", description = "Calculadora agronômica a partir dos dados da análise de solo")
public class SoilCalculationHistoryController {

    private final SaveSoilCalculationService saveService;
    private final ListSoilCalculationsService listService;
    private final DeleteSoilCalculationService deleteService;

    @PostMapping("/fields/{fieldId}/agro-calculations/soil-fertility-indices")
    @Operation(summary = "Calcula e grava os índices no histórico do talhão")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveFertilityIndices(
            @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
            @RequestBody @Valid SoilSampleRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando índices no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveFertilityIndices(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @PostMapping("/fields/{fieldId}/agro-calculations/cation-balance")
    @Operation(summary = "Calcula e grava o balanço de cátions no histórico do talhão")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveCationBalance(
            @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
            @RequestBody @Valid SoilSampleRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando balanço de cátions no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveCationBalance(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @PostMapping("/fields/{fieldId}/agro-calculations/liming")
    @Operation(summary = "Calcula e grava a necessidade de calagem no histórico do talhão")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveLiming(
            @PathVariable Long fieldId,
            @RequestBody @Valid LimingRequirementRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando calagem no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveLiming(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @PostMapping("/fields/{fieldId}/agro-calculations/liming-aluminum-calcium-magnesium")
    @Operation(summary = "Calcula e grava a calagem pelo Al e Ca+Mg no histórico do talhão")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos para o cálculo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveAluminumCalciumMagnesiumLiming(
            @PathVariable Long fieldId,
            @RequestBody @Valid AluminumCalciumMagnesiumLimingRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando calagem pelo Al e Ca+Mg no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveAluminumCalciumMagnesiumLiming(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @PostMapping("/fields/{fieldId}/agro-calculations/liming-smp")
    @Operation(summary = "Calcula e grava a calagem pelo índice SMP no histórico do talhão", description = """
            Recalcula no servidor a partir da entrada (o cliente nunca envia o resultado) e grava a
            fita, a aplicação e os avisos de solo pouco tamponado e do plantio direto.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos para o cálculo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveSmpLiming(
            @PathVariable Long fieldId,
            @RequestBody @Valid SmpLimingRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando calagem pelo SMP no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveSmpLiming(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @PostMapping("/fields/{fieldId}/agro-calculations/gypsum")
    @Operation(summary = "Calcula e grava a necessidade de gesso no histórico do talhão")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveGypsum(
            @PathVariable Long fieldId,
            @RequestBody @Valid GypsumRequirementRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando gessagem no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveGypsum(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @PostMapping("/fields/{fieldId}/agro-calculations/gypsum-boletim-100")
    @Operation(summary = "Calcula e grava o gesso pelo Boletim 100 no histórico do talhão")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cálculo gravado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos para o cálculo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilCalculationResponse> saveBoletim100Gypsum(
            @PathVariable Long fieldId,
            @RequestBody @Valid Boletim100GypsumRequest request,
            @Parameter(description = "Camada do laudo de onde vieram os teores; ausente quando foram digitados") @RequestParam(required = false) Long soilAnalysisLayerId,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não grava outro cálculo: devolve o já gravado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Gravando gessagem pelo Boletim 100 no histórico: fieldId={}", fieldId);
        return created(SoilCalculationResponse.from(
                saveService.saveBoletim100Gypsum(fieldId, request.toDomain(), CalculationOrigin.manual(soilAnalysisLayerId, clientRequestId), jwt.getSubject())));
    }

    @GetMapping("/fields/{fieldId}/agro-calculations")
    @Operation(summary = "Histórico de cálculos do talhão", description = """
            Lista os cálculos gravados, do mais recente para o mais antigo, com a entrada, o
            resultado e a metodologia usada em cada um.
            """)
    @ApiResponse(responseCode = "200", description = "Histórico retornado")
    public ResponseEntity<Page<SoilCalculationResponse>> listByField(
            @PathVariable Long fieldId,
            @Parameter(hidden = true) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Listando histórico de cálculos: fieldId={}", fieldId);
        return ResponseEntity.ok(listService.execute(fieldId, jwt.getSubject(), pageable)
                .map(SoilCalculationResponse::from));
    }

    @DeleteMapping("/agro-calculations/{id}")
    @Operation(summary = "Exclui um cálculo do histórico")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Cálculo excluído"),
            @ApiResponse(responseCode = "404", description = "Cálculo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Excluindo cálculo do histórico: id={}", id);
        deleteService.execute(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<SoilCalculationResponse> created(SoilCalculationResponse body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
