package com.safralogic.backend.modules.operation.domain.dto.response;

import java.time.LocalDate;

public record OperationResponseDetails(
                String tipo,
                LocalDate data,
                String nomeTalhao,
                String nomeFazenda,
                String cidade,
                String estado,
                String nomeProdutor) {
}
