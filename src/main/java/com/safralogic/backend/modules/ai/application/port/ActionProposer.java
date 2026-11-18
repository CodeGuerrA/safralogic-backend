package com.safralogic.backend.modules.ai.application.port;

import java.util.List;

import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionCommand;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/** O que as ferramentas do modelo podem fazer com uma gravação: só propor. Gravar fica para o clique do dono. */
public interface ActionProposer {

    PendingAction propose(String userId, ActionType type, List<String> summaryLines, String link,
            ActionCommand command);
}
