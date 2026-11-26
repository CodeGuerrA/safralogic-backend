package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/** Pedido para concluir uma operação pendente. O relato é do que a PESSOA disse que foi feito. */
public record FinalizeOperationToolRequest(
        @ToolParam(description = "The numeric ID of the pending operation to complete (from searchPendingOperationsByField). Internal use only: never show it to the user.") Long operationId,

        @ToolParam(description = "What was done in the field, in the user's own words (e.g. 'Aplicado 2 L/ha, sem vento'). Mandatory, up to 2000 characters. If the user did not say it, ASK for it before calling the tool; never invent it.") String completionNotes) {
}
