package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.math.BigDecimal;

import org.springframework.ai.tool.annotation.ToolParam;

/** Pedido para lançar o custo de uma operação. O valor é o que a PESSOA disse, nunca calculado pelo modelo. */
public record OperationCostToolRequest(
        @ToolParam(description = "The numeric ID of the operation (from searchPendingOperationsByField or listOperationsWithoutCost). Internal use only: never show it to the user.") Long operationId,

        @ToolParam(description = "Total cost in reais (R$), 0 or more, up to 2 decimal places, exactly as the user said (e.g. 1533.95). Never estimate or compute it.") BigDecimal cost) {
}
