package com.safralogic.backend.modules.operation.domain.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

public record OperationResponseDetails(
        String tipo,
        LocalDate data,
        LocalTime hora,
        String nomeTalhao,
        String nomeFazenda,
        String cidade,
        String estado,
        String nomeProdutor) {
}
