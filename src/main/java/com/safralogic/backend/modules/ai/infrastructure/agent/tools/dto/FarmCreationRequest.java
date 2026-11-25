package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

public record FarmCreationRequest(
                @ToolParam(description = "The name of the farm to create.") String farmName,

                @ToolParam(description = "The city where the farm is located.") String city,

                @ToolParam(description = "The state where the farm is located (e.g., SP, MT).") String state,

                @ToolParam(required = false, description = "The name of the producer who owns the farm. If the person did not say, call without it: the tool shows the person's producers as buttons.") String producerName) {

}
