package com.safralogic.backend.modules.ai.application.worker.enums;

public enum RouteDecision {
    PRODUCER,
    FARM,
    FIELD,
    OPERATION,
    SOIL_ANALYSIS,
    VISIT,
    SEASON_RESULT,
    SIMPLE_AGRO,
    /** Não é uma área: a pessoa pede para voltar à tarefa em espera. */
    RESUME
}
