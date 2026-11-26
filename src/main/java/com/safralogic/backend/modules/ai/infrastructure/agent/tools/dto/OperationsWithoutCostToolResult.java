package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/** As operações sem custo de um talhão, ou só o aviso quando o talhão não foi achado ou não tem safra. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OperationsWithoutCostToolResult(
        @JsonProperty("mensagem") String message,
        @JsonProperty("operacoes") List<OperationWithoutCostToolResult> operations) {
}
