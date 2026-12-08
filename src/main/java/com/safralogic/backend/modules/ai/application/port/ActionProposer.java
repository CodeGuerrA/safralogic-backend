package com.safralogic.backend.modules.ai.application.port;

import java.util.List;

import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionCommand;
import com.safralogic.backend.modules.ai.domain.model.InputActionCommand;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/** O que as ferramentas do modelo podem fazer com uma gravação: só propor. Gravar fica para o clique do dono. */
public interface ActionProposer {

    /**
     * @param conversationId a conversa na memória do especialista que propõe: se a pessoa cancelar, a nota de que
     *                       não deve repropor vai para ela
     */
    PendingAction propose(String userId, String conversationId, ActionType type, List<String> summaryLines,
            String link, ActionCommand command);

    /**
     * Como {@link #propose}, para a gravação que precisa de algo digitado no cartão (o CPF/CNPJ do produtor): o valor
     * vai do cartão ao servidor no confirmar, sem passar pelo modelo.
     */
    PendingAction proposeWithInput(String userId, String conversationId, ActionType type, List<String> summaryLines,
            String link, InputActionCommand command);
}
