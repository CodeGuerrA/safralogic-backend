package com.safralogic.backend.modules.operation.api.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;

import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

public record CreateOperationRequest(
        @NotNull(message = "O talhão é obrigatório") @Schema(description = "ID of the associated field", example = "1") Long fieldId,
        
        @Schema(description = "ID of the associated cycle", example = "1") Long cycleId,

        @NotNull(message = "O tipo da operação é obrigatório") @Schema(description = "Type of operation", example = "PLANTING") OperationType type,
        
        @Schema(description = "Status of the operation", example = "PENDING") OperationStatus status,

        @NotNull(message = "A data é obrigatória") @Schema(description = "Date of the operation") LocalDate date,

        @NotNull(message = "A hora é obrigatória") @Schema(description = "Time of the operation") LocalTime time,

        @NotNull(message = "A área é obrigatória") @Positive(message = "A área deve ser maior que zero") @DecimalMax(value = "99999999.99", message = "A área da operação é grande demais. O máximo é 99.999.999,99 ha.") @Schema(description = "Operating area in hectares", example = "150.0") BigDecimal area,

        @Schema(description = "Equipment used", example = "Uniport 3030") @Size(max = 255, message = "O equipamento deve ter no máximo 255 caracteres") String equipment,

        @Schema(description = "Operator name", example = "João Silva") @Size(max = 255, message = "O operador deve ter no máximo 255 caracteres") String operator,

        @Schema(description = "Product description (if applicable)") String productDescription,

        @Schema(description = "Dosage (if applicable)") @Size(max = 255, message = "A dosagem deve ter no máximo 255 caracteres") String dosage,

        @Schema(description = "Crop variety (if Harvesting)") @Size(max = 255, message = "A variedade deve ter no máximo 255 caracteres") String cropVariety,

        @DecimalMax(value = "99999999.99", message = "A produtividade estimada é grande demais. O máximo é 99.999.999,99.") @Schema(description = "Estimated yield (if Harvesting)", example = "60.5") BigDecimal estimatedYield,

        @DecimalMax(value = "999.99", message = "A umidade do grão é grande demais. O máximo é 999,99%.") @Schema(description = "Grain moisture percentage (if Harvesting)", example = "13.5") BigDecimal grainMoisture,

        @Schema(description = "Destination or Storage (if Harvesting)") @Size(max = 255, message = "O destino deve ter no máximo 255 caracteres") String destination,
        
        @Schema(description = "ID of linked visit", example = "1") @JsonProperty("visitaVinculada") Long linkedVisitId,

        @Schema(description = "Identificador de envio gerado pelo cliente (UUID). Opcional. Com ele, reenviar a mesma criação (app offline) não duplica: devolve 200 com a operação já criada.", nullable = true) UUID clientRequestId,

        @DecimalMin(value = "0.00", message = "O custo não pode ser negativo.") @Digits(integer = 10, fraction = 2, message = "O custo deve ter até 10 dígitos inteiros e 2 casas decimais (centavos).") @Schema(description = "Custo total da operação em R$ (valor da nota fiscal do serviço ou do insumo). Opcional.", example = "1533.95", nullable = true) BigDecimal cost) {
}
