package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Um lançamento do extrato do insumo; a quantidade leva sinal (saída negativa). */
public record StockMovementToolResult(
        @JsonProperty("data") LocalDate date,
        @JsonProperty("tipo") String type,
        @JsonProperty("quantidade") BigDecimal quantity,
        @JsonProperty("custoUnitario") BigDecimal unitCost,
        @JsonProperty("custoTotal") BigDecimal totalCost,
        @JsonProperty("observacao") String note) {
}
