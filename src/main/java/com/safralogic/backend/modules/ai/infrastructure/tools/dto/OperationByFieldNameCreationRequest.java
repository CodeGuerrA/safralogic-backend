package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.ai.tool.annotation.ToolParam;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Requisito para agendar uma operação via ferramenta de IA, identificando o
 * talhão apenas pelo nome.
 */
public record OperationByFieldNameCreationRequest(
                @NotBlank @ToolParam(description = "The name of the field (talhão) where the operation occurred.") String fieldName,

                @NotNull @ToolParam(description = "The type of agricultural operation (PLANTING, SPRAYING, FERTILIZING, HARVESTING, LIMING, OTHER).") OperationType type,

                @NotBlank @ToolParam(description = "The date of the operation (YYYY-MM-DD).") String date,

                @NotBlank @ToolParam(description = "The time of the operation (HH:mm).") String time,

                @NotNull @Positive @ToolParam(description = "The area covered by the operation in hectares.") BigDecimal area,

                @NotBlank @ToolParam(description = "The equipment used for the operation.") String equipment,

                @NotBlank @ToolParam(description = "The name of the operator responsible for the task.") String operator,

                @ToolParam(description = "Description/name of the products used (ex: NPK 04-14-08). REQUIRED for PLANTING, SPRAYING, FERTILIZING, LIMING, and OTHER types.") String productDescription,

                @ToolParam(description = "The dosage/rate of the products used (ex: 200 mL/ha). REQUIRED for PLANTING, SPRAYING, FERTILIZING, LIMING, and OTHER types.") String dosage,

                @ToolParam(description = "The variety/cultivar of the crop (ex: Soja TMG). REQUIRED for HARVESTING type.") String cropVariety,

                @ToolParam(description = "Estimated productivity yield (sc/ha). REQUIRED for HARVESTING type.") BigDecimal estimatedYield,

                @ToolParam(description = "Grain moisture level (%). REQUIRED for HARVESTING type.") BigDecimal grainMoisture,

                @ToolParam(description = "Where the harvest will be stored or delivered. REQUIRED for HARVESTING type.") String destination,

                @NotBlank @ToolParam(description = "The unique identifier of the user creating the operation.") String userId) {
}
