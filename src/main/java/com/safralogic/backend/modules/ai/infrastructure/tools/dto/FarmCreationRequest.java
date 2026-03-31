package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

public record FarmCreationRequest(
                @ToolParam(description = "The name of the farm to create.") String farmName,

                @ToolParam(description = "The city where the farm is located.") String city,

                @ToolParam(description = "The state where the farm is located (e.g., SP, MT).") String state,

                @ToolParam(description = "The name of the producer who owns the farm.") String producerName,

                @ToolParam(description = "The unique identifier of the user creating the farm.") String userId) {

}
