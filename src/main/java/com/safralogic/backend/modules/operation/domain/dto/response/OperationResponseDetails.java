package com.safralogic.backend.modules.operation.domain.dto.response;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Operação com os nomes de talhão, fazenda e produtor, para a ferramenta da IA. Os identificadores Java são em
 * inglês; o JSON mantém os nomes de sempre (é o que o modelo lê).
 */
public record OperationResponseDetails(
        @JsonProperty("tipo") String type,
        @JsonProperty("data") LocalDate date,
        @JsonProperty("nomeTalhao") String fieldName,
        @JsonProperty("nomeFazenda") String farmName,
        @JsonProperty("cidade") String city,
        @JsonProperty("estado") String state,
        @JsonProperty("nomeProdutor") String producerName) {
}
