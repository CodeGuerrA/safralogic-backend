package com.safralogic.backend.modules.soilanalysis.api.controller;

import java.io.InputStream;
import java.util.List;

import java.util.UUID;

import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.multipart.MultipartFile;


import com.safralogic.backend.modules.soilanalysis.api.dto.request.SoilAnalysisLayerReviewRequest;
import com.safralogic.backend.modules.soilanalysis.api.dto.request.SoilSampleLinkRequest;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.PlausibleRangeResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisLayerResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisResponse;
import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapper;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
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
@Tag(name = "Soil Analyses", description = "Endpoints para gerenciamento de Análises de Solo")
public class SoilAnalysisController {

    private final SoilAnalysisModuleFacade facade;
    private final SoilAnalysisApiMapper mapper;

    @PostMapping("/fields/{fieldId}/soil-analyses")
    @Operation(summary = "Upload de análise de solo", description = "Faz upload de um PDF de análise de solo associado a um talhão. Apenas arquivos PDF são aceitos.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Análise enviada com sucesso", content = @Content(schema = @Schema(implementation = SoilAnalysisResponse.class))),
            @ApiResponse(responseCode = "400", description = "Arquivo inválido (não é PDF)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erro ao salvar arquivo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilAnalysisResponse> upload(
            @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não cria outro laudo nem dispara outra leitura por IA: devolve o já criado, com a mesma resposta da primeira vez. Vale por usuário; em outro talhão responde 409.") @RequestParam(value = "clientRequestId", required = false) UUID clientRequestId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Upload de análise de solo: fieldId={}, fileName={}", fieldId, file.getOriginalFilename());
        SoilAnalysis saved = facade.upload(fieldId, file, jwt.getSubject(), clientRequestId);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(saved));
    }

    @GetMapping("/cycles/{cycleId}/soil-analyses")
    @Operation(summary = "Listar análises de solo do ciclo", description = "Lista paginada de análises de solo de um ciclo de cultura.")
    @ApiResponse(responseCode = "200", description = "Lista retornada")
    public ResponseEntity<Page<SoilAnalysisResponse>> listByCycle(
            @Parameter(description = "ID do ciclo", required = true) @PathVariable Long cycleId,
            @Parameter(hidden = true) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Listando análises de solo do ciclo: cycleId={}", cycleId);
        Page<SoilAnalysisResponse> response = facade.listByCycle(cycleId, pageable, jwt.getSubject()).map(mapper::toResponse);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/fields/{fieldId}/soil-analyses")
    @Operation(summary = "Listar análises de solo", description = "Lista paginada de análises de solo do talhão.")
    @ApiResponse(responseCode = "200", description = "Lista retornada")
    public ResponseEntity<Page<SoilAnalysisResponse>> listByField(
            @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
            @Parameter(hidden = true) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Listando análises de solo: fieldId={}", fieldId);
        Page<SoilAnalysisResponse> response = facade.listByField(fieldId, pageable, jwt.getSubject()).map(mapper::toResponse);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/soil-analyses/{id}")
    @Operation(summary = "Buscar análise de solo", description = "Retorna os detalhes de uma análise de solo pelo ID.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Análise encontrada"),
            @ApiResponse(responseCode = "404", description = "Análise não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilAnalysisResponse> findById(
            @Parameter(description = "ID da análise de solo", required = true) @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Buscando análise de solo: id={}", id);
        return ResponseEntity.ok(mapper.toResponse(facade.findById(id, jwt.getSubject())));
    }

    @GetMapping("/soil-analyses/pdf/{objectKey:.+}")
    @Operation(summary = "Download do PDF", description = "Faz o download do PDF de análise de solo armazenado no MinIO.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF retornado"),
            @ApiResponse(responseCode = "404", description = "Laudo ou arquivo não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Falha ao ler o armazenamento", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<InputStreamResource> getPdf(
            @Parameter(description = "Chave do objeto no MinIO") @PathVariable String objectKey,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Download de PDF: objectKey={}", objectKey);
        // Laudo inexistente ou de outro usuário e objeto ausente no storage já viram 404 (BusinessException);
        // falha de comunicação com o storage segue para o tratador global como erro do servidor.
        InputStream stream = facade.getPdf(objectKey, jwt.getSubject());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(stream));
    }

    @DeleteMapping("/soil-analyses/{id}")
    @Operation(summary = "Excluir análise de solo", description = "Remove permanentemente a análise de solo e o PDF do MinIO.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Análise excluída"),
            @ApiResponse(responseCode = "404", description = "Análise não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "ID da análise de solo", required = true) @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Excluindo análise de solo: id={}", id);
        facade.delete(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/soil-analyses/plausible-ranges")
    @Operation(summary = "Faixas plausíveis dos atributos do laudo", description = """
            Os mesmos limites que a leitura do laudo confere (PlausibleRange), para a calculadora
            mostrar ao lado de cada campo. Cátions e H+Al vêm na unidade pedida (cmolc/dm³ ou
            mmolc/dm³); os demais atributos, na unidade canônica. Valor fora da faixa é atípico e
            merece conferência, não é erro garantido.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Faixas na ordem da tabela"),
            @ApiResponse(responseCode = "400", description = "Unidade sem conversão (mg/dm³ depende do cátion)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<List<PlausibleRangeResponse>> plausibleRanges(
            @Parameter(description = "Unidade dos teores de carga", example = "CMOLC_DM3") @RequestParam(defaultValue = "CMOLC_DM3") ReportedUnit unit) {

        return ResponseEntity.ok(facade.plausibleRanges(unit).stream().map(PlausibleRangeResponse::from).toList());
    }

    @GetMapping("/soil-analyses/{id}/layers")
    @Operation(summary = "Listar as profundidades extraídas do laudo", description = "Devolve uma entrada por profundidade, com os teores já normalizados: cátions em cmolc/dm³ e argila em %.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Camadas do laudo"),
            @ApiResponse(responseCode = "404", description = "Análise não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<List<SoilAnalysisLayerResponse>> listLayers(
            @Parameter(description = "ID da análise de solo", required = true) @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(mapper.toLayerResponses(facade.listLayers(id, jwt.getSubject())));
    }

    @PostMapping("/soil-analyses/{id}/extract")
    @Operation(summary = "Reprocessar a leitura do laudo", description = "Relê o PDF e regrava os valores por profundidade. Usado quando a extração automática falhou ou o laudo foi substituído. Num laudo revisado, apagaria as correções: exige force=true.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Reprocessamento aceito"),
            @ApiResponse(responseCode = "404", description = "Análise não encontrada ou de talhão de outro usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Laudo revisado (confirme com force=true) ou leitura já em andamento", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Void> reextract(
            @Parameter(description = "ID da análise de solo", required = true) @PathVariable Long id,
            @Parameter(description = "Reprocessa mesmo um laudo revisado, apagando as correções") @RequestParam(defaultValue = "false") boolean force,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Reprocessando extração da análise: id={}, force={}", id, force);
        facade.reextract(id, force, jwt.getSubject());
        return ResponseEntity.accepted().build();
    }

    @PatchMapping("/soil-analyses/{id}/layers/{layerId}")
    @Operation(summary = "Revisar os valores lidos de uma camada", description = "Corrige os teores lidos do laudo. Reconfere os índices impressos e as faixas plausíveis, guarda o valor original de cada campo corrigido e marca o laudo como revisado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Camada revisada, já reconferida"),
            @ApiResponse(responseCode = "400", description = "Valor negativo, com mais casas decimais que o campo guarda ou campo desconhecido", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Análise, camada ou talhão não encontrado (ou de outro usuário)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilAnalysisLayerResponse> reviewLayer(
            @Parameter(description = "ID da análise de solo", required = true) @PathVariable Long id,
            @Parameter(description = "ID da camada", required = true) @PathVariable Long layerId,
            @Valid @RequestBody SoilAnalysisLayerReviewRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(mapper.toLayerResponse(
                facade.reviewLayer(id, layerId, request.values(), request.unitsOrEmpty(), jwt.getSubject())));
    }

    @PutMapping("/soil-analyses/{id}/layers/{layerId}/field")
    @Operation(summary = "Ligar uma amostra do laudo ao talhão dela", description = """
            Laudo com várias amostras (um PDF com as amostras de vários talhões): cada amostra vai para o
            talhão dela, da mesma fazenda do laudo, e passa a aparecer nele e a entrar no diagnóstico
            dele. Quando o laudo não informa a profundidade, ela vem aqui (0-20 cm libera a calagem); a
            impressa pelo laboratório nunca é trocada. fieldId nulo desliga a amostra.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Amostra ligada (ou desligada)"),
            @ApiResponse(responseCode = "400", description = "Talhão de outra fazenda, profundidade inválida ou já impressa no laudo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Análise, camada ou talhão não encontrado (ou de outro usuário)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilAnalysisLayerResponse> linkSample(
            @Parameter(description = "ID da análise de solo", required = true) @PathVariable Long id,
            @Parameter(description = "ID da camada (amostra)", required = true) @PathVariable Long layerId,
            @RequestBody SoilSampleLinkRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(mapper.toLayerResponse(facade.linkSample(id, layerId, request.fieldId(),
                request.depthFromCm(), request.depthToCm(), jwt.getSubject())));
    }
}
