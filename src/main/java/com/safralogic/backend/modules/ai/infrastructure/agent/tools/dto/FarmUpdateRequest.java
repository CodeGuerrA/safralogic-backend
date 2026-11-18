package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/** Edição de fazenda pelo chat. */
public record FarmUpdateRequest(
                @ToolParam(description = "The CURRENT name of the farm to edit (used only to find the record).") String farmName,

                @ToolParam(required = false, description = "The new farm name. Omit when the name does not change.") String newName,

                @ToolParam(required = false, description = "The new city. Omit when it does not change.") String city,

                @ToolParam(required = false, description = "The new state (e.g., SP, MT). Omit when it does not change.") String state) {
}
