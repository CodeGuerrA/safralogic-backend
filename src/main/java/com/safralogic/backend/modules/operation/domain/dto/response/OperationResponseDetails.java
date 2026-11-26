package com.safralogic.backend.modules.operation.domain.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Operação com a hora, a situação (o rótulo: "Pendente" ou "Concluída") e os nomes de talhão, fazenda e produtor. O JSON que a ferramenta da IA devolve ao modelo é
 * montado na borda do módulo {@code ai} (OperationDetailsToolResult), não aqui.
 */
public record OperationResponseDetails(
        String type,
        LocalDate date,
        LocalTime time,
        String status,
        String fieldName,
        String farmName,
        String city,
        String state,
        String producerName) {
}
