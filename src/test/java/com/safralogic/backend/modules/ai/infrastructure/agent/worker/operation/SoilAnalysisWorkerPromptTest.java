package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Dois laudos de mesmo nome no mesmo minuto: o botão leva "nº N da lista", e é a linha N da tabela que vale. */
class SoilAnalysisWorkerPromptTest {

    @Test
    void prompt_buttonWithThePositionInTheList_usesThatRowOfTheTable_withoutAskingAgain() {
        assertThat(SoilAnalysisWorker.SYSTEM_PROMPT)
                .contains("When the click also says \"nº N da lista\", use the row whose # is N")
                .contains("never ask in text which one");
    }
}
