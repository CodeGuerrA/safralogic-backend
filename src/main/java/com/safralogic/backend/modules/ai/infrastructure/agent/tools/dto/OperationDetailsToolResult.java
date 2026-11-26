package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/**
 * Operação com a hora, a situação e os nomes de talhão, fazenda e produtor, como a ferramenta da IA a devolve. Os identificadores
 * Java são em inglês; o JSON mantém os nomes de sempre, que é o que o modelo lê.
 */
public record OperationDetailsToolResult(
        @JsonProperty("tipo") String type,
        @JsonProperty("data") LocalDate date,
        @JsonProperty("hora") LocalTime time,
        @JsonProperty("situacao") String status,
        @JsonProperty("nomeTalhao") String fieldName,
        @JsonProperty("nomeFazenda") String farmName,
        @JsonProperty("cidade") String city,
        @JsonProperty("estado") String state,
        @JsonProperty("nomeProdutor") String producerName) {

    public static OperationDetailsToolResult from(OperationResponseDetails details) {
        return new OperationDetailsToolResult(details.type(), details.date(), details.time(), details.status(),
                details.fieldName(), details.farmName(), details.city(), details.state(), details.producerName());
    }
}
