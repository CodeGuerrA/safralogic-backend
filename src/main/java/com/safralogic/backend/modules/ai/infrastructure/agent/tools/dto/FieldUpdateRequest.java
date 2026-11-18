package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.math.BigDecimal;

import org.springframework.ai.tool.annotation.ToolParam;

/** Edição de talhão pelo chat. */
public record FieldUpdateRequest(
                @ToolParam(description = "The CURRENT identification (name) of the field to edit (used only to find the record).") String fieldName,

                @ToolParam(required = false, description = "The new identification. Omit when it does not change.") String newIdentification,

                @ToolParam(required = false, description = "The new area in hectares. Omit when it does not change.") BigDecimal area,

                @ToolParam(required = false, description = "The new current crop. Omit when it does not change.") String currentCrop,

                @ToolParam(required = false, description = "The new soil type. Omit when it does not change.") String soilType) {
}
