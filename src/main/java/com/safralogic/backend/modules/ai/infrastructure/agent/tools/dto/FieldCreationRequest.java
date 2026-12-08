package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.math.BigDecimal;

import org.springframework.ai.tool.annotation.ToolParam;

public record FieldCreationRequest(
                @ToolParam(required = false, description = "The name of the farm where the field will be created. If the person did not say, call without it: the tool shows the person's farms as buttons.") String farmName,

                @ToolParam(description = "The identification or name of the field.") String identification,

                @ToolParam(description = "The area of the field in hectares.") BigDecimal area,

                @ToolParam(required = false, description = "The current crop being grown in the field (e.g., SOJA, MILHO). Only if the person said it.") String currentCrop,

                @ToolParam(required = false, description = "The type of soil in the field (e.g., ARGILOSO, ARENOSO). Only if the person said it.") String soilType) {

}
