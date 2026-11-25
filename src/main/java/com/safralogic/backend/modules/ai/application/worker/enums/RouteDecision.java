package com.safralogic.backend.modules.ai.application.worker.enums;

public enum RouteDecision {
    PRODUCER,
    FARM,
    FIELD,
    OPERATION,
    SOIL_ANALYSIS,
    VISIT,
    SEASON_RESULT,
    /** Interpretar o laudo, calagem, gesso, adubação e ZARC de um talhão: só leitura, o servidor faz a conta. */
    SOIL_CALCULATION,
    SIMPLE_AGRO,
    /** Não é uma área: a pessoa pede para voltar à tarefa em espera. */
    RESUME
}
