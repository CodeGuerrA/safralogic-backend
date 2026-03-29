package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

public record OperationData(
        Long id,
        String tipo,
        String data,
        String hora,
        Long fieldId,
        String nomeTalhao,
        String nomeFazenda,
        String cidadeFazenda,
        String estadoFazenda) {
}
