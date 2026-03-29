package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

public record OperationData(
        String tipo,
        String data,
        String hora,
        String nomeTalhao,
        String nomeFazenda,
        String cidadeFazenda,
        String estadoFazenda) {
}
