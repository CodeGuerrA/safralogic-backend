package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Um alerta como a ferramenta da IA o devolve ao modelo: sem identificador (o modelo só conversa, não age sobre
 * o alerta). Os identificadores Java são em inglês; o JSON mantém os nomes em português que o modelo lê.
 */
public record AlertToolResult(
        @JsonProperty("tipo") String type,
        @JsonProperty("urgencia") String urgency,
        @JsonProperty("mensagem") String message,
        @JsonProperty("fazenda") String farmName,
        @JsonProperty("talhao") String fieldName,
        @JsonProperty("dataReferencia") LocalDate referenceDate,
        @JsonProperty("diasDeAtraso") Integer daysLate,
        @JsonProperty("lido") boolean read) {
}
