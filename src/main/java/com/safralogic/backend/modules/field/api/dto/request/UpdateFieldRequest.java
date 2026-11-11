package com.safralogic.backend.modules.field.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request DTO para atualização de Talhão.
 */
@Schema(description = "Payload para atualização de um talhão existente")
public record UpdateFieldRequest(

        @Schema(description = "Nome ou código de identificação do talhão", example = "Gleba B") @NotBlank(message = "A identificação do talhão é obrigatória") @Size(max = 100, message = "A identificação deve ter no máximo 100 caracteres") String identification,

        @Schema(description = "Área em hectares (ha)", example = "200.0") @NotNull(message = "A área é obrigatória") @DecimalMin(value = "0.01", message = "A área deve ser maior que zero") @DecimalMax(value = "99999999.9999", message = "A área do talhão é grande demais. O máximo é 99.999.999 ha.") BigDecimal area,

        @Schema(description = "Cultura atual plantada (opcional)", example = "Milho safrinha", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 255, message = "A cultura atual deve ter no máximo 255 caracteres") String currentCrop,

        @Schema(description = "Tipo de solo", example = "Arenoso") @NotBlank(message = "O tipo de solo é obrigatório") @Size(max = 255, message = "O tipo de solo deve ter no máximo 255 caracteres") String soilType) {
}
