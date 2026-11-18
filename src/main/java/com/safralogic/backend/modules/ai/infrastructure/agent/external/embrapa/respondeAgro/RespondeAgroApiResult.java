package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro;

public record RespondeAgroApiResult(
        String question,
        String answer,
        String book,
        String chapter,
        int year,
        String epub,
        String pdf) {
}
