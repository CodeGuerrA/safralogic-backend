package com.safralogic.backend.modules.operation.api.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import com.safralogic.backend.shared.sync.Versioned;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

public record OperationResponse(
        @Schema(description = "Operation ID", example = "1") Long id,

        @Schema(description = "ID of the associated field", example = "1") Long fieldId,

        @Schema(description = "ID of the associated cycle", example = "current") String cycleId,

        @Schema(description = "Type of operation", example = "PLANTING") OperationType type,

        @Schema(description = "Status of the operation", example = "PENDING") OperationStatus status,

        @Schema(description = "Date of the operation") LocalDate date,

        @Schema(description = "Time of the operation") LocalTime time,

        @Schema(description = "Operating area in hectares", example = "150.0") BigDecimal area,

        @Schema(description = "Equipment used") String equipment,

        @Schema(description = "Operator name") String operator,

        @Schema(description = "Product description (if applicable)") String productDescription,

        @Schema(description = "Dosage (if applicable)") String dosage,

        @Schema(description = "Crop variety (if Harvesting)") String cropVariety,

        @Schema(description = "Estimated yield (if Harvesting)") BigDecimal estimatedYield,

        @Schema(description = "Grain moisture percentage (if Harvesting)") BigDecimal grainMoisture,

        @Schema(description = "Destination or Storage (if Harvesting)") String destination,

        @Schema(description = "O que foi feito, escrito ao finalizar; ausente se nunca finalizada", nullable = true) String completionNotes,

        @Schema(description = "ID of linked visit", example = "1") @JsonProperty("visitaVinculada") Long linkedVisitId,

        @Schema(description = "Data de criação; ausente em operação antiga", nullable = true) LocalDateTime createdAt,

        @Schema(description = "Data da última alteração; ausente se nunca alterada", nullable = true) LocalDateTime updatedAt,

        @Schema(description = "Custo total da operação em R$; ausente quando não informado", nullable = true) BigDecimal cost) implements Versioned {
}
