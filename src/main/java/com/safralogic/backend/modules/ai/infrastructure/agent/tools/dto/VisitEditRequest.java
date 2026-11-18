package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/** Edição de visita técnica aberta, pelo chat. */
public record VisitEditRequest(
                @ToolParam(description = "The internal numeric ID of the visit, taken from listVisitsByField. NEVER shown to the user.") Long visitId,

                @ToolParam(required = false, description = "The new title. Omit when it does not change.") String title,

                @ToolParam(required = false, description = "The new diagnosis text. Omit when it does not change.") String diagnosis,

                @ToolParam(required = false, description = "The new activities text. Omit when it does not change.") String activities,

                @ToolParam(required = false, description = "The new next steps text. Omit when it does not change.") String nextSteps) {
}
