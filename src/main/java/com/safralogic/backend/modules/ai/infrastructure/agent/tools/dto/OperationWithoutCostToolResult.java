package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Operação da safra em andamento ainda sem custo; o {@code id} é de uso interno da IA e NUNCA vai ao usuário. */
public record OperationWithoutCostToolResult(
        @JsonProperty("id") Long id,
        @JsonProperty("tipo") String type,
        @JsonProperty("data") LocalDate date,
        @JsonProperty("situacao") String status) {
}
