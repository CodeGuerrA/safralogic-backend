package com.safralogic.backend.modules.ai.domain.model;

import java.util.UUID;

import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;

/**
 * Resultado de confirmar, cancelar ou desfazer.
 *
 * @param link        caminho da tela do registro, ou nulo
 * @param undoActionId id da ação que desfaz o que foi gravado, ou nulo
 */
public record ActionOutcome(ActionStatus status, String message, String link, UUID undoActionId) {

    public static ActionOutcome saved(String message, String link, UUID undoActionId) {
        return new ActionOutcome(ActionStatus.SAVED, message, link, undoActionId);
    }

    public static ActionOutcome undone(String message, String link) {
        return new ActionOutcome(ActionStatus.UNDONE, message, link, null);
    }

    public static ActionOutcome cancelled() {
        return new ActionOutcome(ActionStatus.CANCELLED, "Ação cancelada. Nada foi gravado.", null, null);
    }

    public static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionStatus.FAILED, message, null, null);
    }
}
