package com.safralogic.backend.modules.farm.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * DTO de requisição para gravar a localização geográfica de uma fazenda.
 * As duas coordenadas são obrigatórias juntas — coordenada pela metade não existe.
 */
public record UpdateFarmLocationRequest(

                @Schema(description = "Latitude em graus decimais (WGS 84)", example = "-13.452134") @NotNull(message = "A latitude é obrigatória") @DecimalMin(value = "-90.0", message = "A latitude deve estar entre -90 e 90 graus") @DecimalMax(value = "90.0", message = "A latitude deve estar entre -90 e 90 graus") Double latitude,

                @Schema(description = "Longitude em graus decimais (WGS 84)", example = "-56.089201") @NotNull(message = "A longitude é obrigatória") @DecimalMin(value = "-180.0", message = "A longitude deve estar entre -180 e 180 graus") @DecimalMax(value = "180.0", message = "A longitude deve estar entre -180 e 180 graus") Double longitude) {
}
