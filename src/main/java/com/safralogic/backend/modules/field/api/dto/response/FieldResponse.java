package com.safralogic.backend.modules.field.api.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response DTO representando um Talhão.
 */
@Schema(description = "Resposta contendo os dados de um talhão")
public record FieldResponse(

                @Schema(description = "ID do talhão", example = "1") Long id,

                @Schema(description = "ID da fazenda associada", example = "1") Long farmId,

                @Schema(description = "Identificação do talhão", example = "Gleba A") String identification,

                @Schema(description = "Área em hectares (ha)", example = "150.5") BigDecimal area,

                @Schema(description = "Cultura atual", example = "Soja", nullable = true) String currentCrop,

                @Schema(description = "Tipo de solo", example = "Argiloso") String soilType,

                @Schema(description = "Latitude do ponto do talhão (WGS 84); nula enquanto não localizado", nullable = true) Double latitude,

                @Schema(description = "Longitude do ponto do talhão (WGS 84); nula enquanto não localizado", nullable = true) Double longitude,

                @Schema(description = "Data de criação do registro") LocalDateTime createdAt,

                @Schema(description = "Data da última atualização do registro") LocalDateTime updatedAt) implements Versioned {
}
