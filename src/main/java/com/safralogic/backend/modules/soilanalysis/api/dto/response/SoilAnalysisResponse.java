package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta de análise de solo")
public record SoilAnalysisResponse(

        @Schema(description = "ID da análise de solo") Long id,
        @Schema(description = "ID do talhão associado") Long fieldId,
        @Schema(description = "Nome original do arquivo PDF") String fileName,
        @Schema(description = "Chave do objeto no MinIO") String objectKey,
        @Schema(description = "Estado da leitura automática do laudo", example = "EXTRACTED") String extractionStatus,
        @Schema(description = "Laboratório emissor, quando o laudo informa") String labName,
        @Schema(description = "Quando um agrônomo revisou os valores lidos; ausente se não houve revisão") LocalDateTime reviewedAt,
        @Schema(description = "Data e hora de criação") LocalDateTime createdAt,
        @Schema(description = "Data e hora da última alteração; ausente se nunca alterado", nullable = true) LocalDateTime updatedAt
) {}
