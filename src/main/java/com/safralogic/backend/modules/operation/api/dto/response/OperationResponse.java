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

        @Schema(description = "Custo total da operação em R$; ausente quando não informado", nullable = true) BigDecimal cost,

        @Schema(description = "Retrato do ZARC no plantio: o veredito da data na janela do talhão, da última gravação; ausente nos outros tipos e quando o ZARC não respondeu", nullable = true) ZarcProofResponse zarc) implements Versioned {

    @Schema(description = "O que o ZARC disse sobre a data do plantio quando a operação foi gravada")
    public record ZarcProofResponse(
            @Schema(description = "IN_WINDOW, OUT_OF_WINDOW, UNAVAILABLE ou PLAN_MISSING (safra sem plano)") String status,
            @Schema(description = "Decêndio da data, 1 a 36", nullable = true) Integer decendio,
            @Schema(description = "Risco do decêndio: 20, 30, 40, ou 0 fora da janela", nullable = true) Integer riskPercent,
            @Schema(description = "Portaria da janela", nullable = true) String ordinance,
            @Schema(description = "Ano-safra da tábua", nullable = true) String safra,
            @Schema(description = "Grupo de ciclo da cultivar avaliado", nullable = true) Integer cultivarCycleCode,
            @Schema(description = "NM aplicado", nullable = true) Integer managementLevel,
            @Schema(description = "Quando a avaliação foi feita") LocalDateTime evaluatedAt) {
    }
}
