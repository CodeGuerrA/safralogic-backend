package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * O extrato de um insumo. Quando o nome não leva a um insumo só, vem apenas o {@code message} (a pergunta ou o
 * aviso) e nenhum lançamento.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockMovementsToolResult(
        @JsonProperty("mensagem") String message,
        @JsonProperty("insumo") String itemName,
        @JsonProperty("unidade") String unit,
        @JsonProperty("saldoAtual") BigDecimal balance,
        @JsonProperty("movimentos") List<StockMovementToolResult> movements) {

    public static StockMovementsToolResult notice(String message) {
        return new StockMovementsToolResult(message, null, null, null, List.of());
    }
}
