package com.safralogic.backend.modules.operation.api.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import io.swagger.v3.oas.annotations.media.Schema;

public record CreateOperationRequest(
        @NotNull(message = "Field ID is mandatory") @Schema(description = "ID of the associated field", example = "1") Long fieldId,
        
        @Schema(description = "ID of the associated cycle", example = "current") String cycleId,

        @NotNull(message = "Operation type is mandatory") @Schema(description = "Type of operation", example = "PLANTING") OperationType type,
        
        @Schema(description = "Status of the operation", example = "PENDING") OperationStatus status,

        @NotNull(message = "Date is mandatory") @Schema(description = "Date of the operation") LocalDate date,

        @NotNull(message = "Time is mandatory") @Schema(description = "Time of the operation") LocalTime time,

        @NotNull(message = "Area is mandatory") @Positive(message = "Area must be positive") @Schema(description = "Operating area in hectares", example = "150.0") BigDecimal area,

        @Schema(description = "Equipment used", example = "Uniport 3030") String equipment,

        @Schema(description = "Operator name", example = "João Silva") String operator,

        @Schema(description = "Product description (if applicable)") String productDescription,

        @Schema(description = "Dosage (if applicable)") String dosage,

        @Schema(description = "Crop variety (if Harvesting)") String cropVariety,

        @Schema(description = "Estimated yield (if Harvesting)", example = "60.5") BigDecimal estimatedYield,

        @Schema(description = "Grain moisture percentage (if Harvesting)", example = "13.5") BigDecimal grainMoisture,

        @Schema(description = "Destination or Storage (if Harvesting)") String destination,
        
        @Schema(description = "Grace period in days", example = "14") Integer carenciaDias,
        
        @Schema(description = "Grace period end date") LocalDate carenciaFim,
        
        @Schema(description = "Reentry time", example = "24h") String reentrada,
        
        @Schema(description = "ID of linked visit", example = "1") Long visitaVinculada) {
}
