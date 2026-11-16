package com.safralogic.backend.modules.ai.domain.enums;

/**
 * Lista FECHADA do que o assistente pode propor. Não existe exclusão: o assistente nunca apaga nada.
 */
public enum ActionType {
    CREATE,
    UPDATE,
    SCHEDULE,
    RESCHEDULE
}
