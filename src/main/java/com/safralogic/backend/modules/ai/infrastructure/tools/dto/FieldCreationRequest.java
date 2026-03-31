package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.math.BigDecimal;

import org.springframework.ai.tool.annotation.ToolParam;

public record FieldCreationRequest(
                @ToolParam(description = "The name of the farm where the field will be created.") String farmName,

                @ToolParam(description = "The identification or name of the field.") String identification,

                @ToolParam(description = "The area of the field in hectares.") BigDecimal area,

                @ToolParam(description = "The current crop being grown in the field (e.g., SOJA, MILHO).") String currentCrop,

                @ToolParam(description = "The type of soil in the field (e.g., ARGILOSO, ARENOSO).") String soilType,

                @ToolParam(description = "The unique identifier of the user creating the field.") String userId) {

}
