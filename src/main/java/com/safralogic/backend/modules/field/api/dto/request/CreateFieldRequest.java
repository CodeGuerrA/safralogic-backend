package com.safralogic.backend.modules.field.api.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request DTO para criação de Talhão.
 */
@Schema(description = "Payload para criação de um novo talhão associado a uma fazenda")
public record CreateFieldRequest(

        @Schema(description = "ID da fazenda associada", example = "1") @NotNull(message = "Farm ID is mandatory") Long farmId,

        @Schema(description = "Nome ou código de identificação do talhão", example = "Gleba A") @NotBlank(message = "Field identification is mandatory") @Size(max = 100, message = "Identification must have a maximum of 100 characters") String identification,

        @Schema(description = "Área em hectares (ha)", example = "150.5") @NotNull(message = "Area is mandatory") @DecimalMin(value = "0.01", message = "Area must be strictly positive") @DecimalMax(value = "99999999.9999", message = "A área do talhão é grande demais. O máximo é 99.999.999 ha.") BigDecimal area,

        @Schema(description = "Cultura atual plantada (opcional)", example = "Soja", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 255, message = "A cultura atual deve ter no máximo 255 caracteres") String currentCrop,

        @Schema(description = "Tipo de solo", example = "Argiloso") @NotBlank(message = "Soil type is mandatory") @Size(max = 255, message = "O tipo de solo deve ter no máximo 255 caracteres") String soilType,

        @Schema(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não cria outro talhão: devolve o já criado, com a mesma resposta da primeira vez. Vale por usuário; em outra fazenda responde 409.") UUID clientRequestId) {

        /** Forma anterior, sem identificador de envio (cliente web). */
        public CreateFieldRequest(Long farmId, String identification, BigDecimal area, String currentCrop,
                        String soilType) {
                this(farmId, identification, area, currentCrop, soilType, null);
        }
}
