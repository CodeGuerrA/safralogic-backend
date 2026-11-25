package com.safralogic.backend.modules.ai.application.port;

import java.util.List;

import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionCommand;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/** O que as ferramentas do modelo podem fazer com uma gravação: só propor. Gravar fica para o clique do dono. */
public interface ActionProposer {

    /**
     * @param conversationId a conversa na memória do especialista que propõe: se a pessoa cancelar, a nota de que
     *                       não deve repropor vai para ela
     */
    PendingAction propose(String userId, String conversationId, ActionType type, List<String> summaryLines,
            String link, ActionCommand command);

    /** Na conversa da própria pessoa, a que os especialistas de ferramentas dividem. */
    default PendingAction propose(String userId, ActionType type, List<String> summaryLines, String link,
            ActionCommand command) {
        return propose(userId, userId, type, summaryLines, link, command);
    }
}
