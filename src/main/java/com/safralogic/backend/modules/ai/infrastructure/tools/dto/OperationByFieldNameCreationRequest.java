package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.math.BigDecimal;

import org.springframework.ai.tool.annotation.ToolParam;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Requisito para agendar uma operação via ferramenta de IA, identificando o
 * talhão apenas pelo nome.
 */
public record OperationByFieldNameCreationRequest(
                @ToolParam(description = "The name of the field (talhão) where the operation occurred.") String fieldName,

                @ToolParam(description = "The type of agricultural operation (e.g., PLANTIO, COLHEITA).") OperationType type,

                @ToolParam(description = "The date of the operation (YYYY-MM-DD).") String date,

                @ToolParam(description = "The time of the operation (HH:mm).") String time,

                @ToolParam(description = "The area covered by the operation in hectares.") BigDecimal area,

                @ToolParam(description = "The equipment used for the operation.") String equipment,

                @ToolParam(description = "The name of the operator responsible for the task.") String operator,

                @ToolParam(description = "Description of the products used (e.g., fertilizers, seeds).") String productDescription,

                @ToolParam(description = "The dosage of the products used.") String dosage,

                @ToolParam(description = "The variety of the crop (if applicable).") String cropVariety,

                @ToolParam(description = "Estimated yield (if applicable).") BigDecimal estimatedYield,

                @ToolParam(description = "Grain moisture level (if applicable).") BigDecimal grainMoisture,

                @ToolParam(description = "The destination of the harvest (if applicable).") String destination,

                @ToolParam(description = "The unique identifier of the user creating the operation.") String userId) {
}
