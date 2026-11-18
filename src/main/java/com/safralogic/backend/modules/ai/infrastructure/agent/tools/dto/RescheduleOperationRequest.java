package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/**
 * Requisito para reagendar uma operação via ferramenta de IA.
 */
public record RescheduleOperationRequest(
        @ToolParam(description = "The numeric ID of the operation to reschedule.") Long operationId,

        @ToolParam(description = "The new date (YYYY-MM-DD).") String newDate,

        @ToolParam(description = "The new time (HH:mm).") String newTime) {
}
