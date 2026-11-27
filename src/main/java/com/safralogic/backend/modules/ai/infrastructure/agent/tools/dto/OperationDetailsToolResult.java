package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonInclude;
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
        @JsonProperty("nomeProdutor") String producerName,
        @JsonProperty("atrasada") @JsonInclude(JsonInclude.Include.NON_NULL) Boolean overdue) {

    /** Sem o campo "atrasada": é o histórico de um talhão, onde a data passada não quer dizer atraso. */
    public static OperationDetailsToolResult from(OperationResponseDetails details) {
        return from(details, null);
    }

    /** Item da agenda (só pendentes): "atrasada" quando a data já passou em relação a hoje. */
    public static OperationDetailsToolResult from(OperationResponseDetails details, LocalDate today) {
        Boolean overdue = today == null ? null : details.date().isBefore(today);
        return new OperationDetailsToolResult(details.type(), details.date(), details.time(), details.status(),
                details.fieldName(), details.farmName(), details.city(), details.state(), details.producerName(),
                overdue);
    }
}
