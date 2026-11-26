package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Um insumo do estoque, sem identificador, com a situação já calculada pelo servidor. */
public record InventoryItemToolResult(
        @JsonProperty("nome") String name,
        @JsonProperty("grupo") String category,
        @JsonProperty("unidade") String unit,
        @JsonProperty("saldo") BigDecimal balance,
        @JsonProperty("estoqueMinimo") BigDecimal minimumBalance,
        @JsonProperty("situacao") String status,
        @JsonProperty("fazenda") String farmName) {
}
