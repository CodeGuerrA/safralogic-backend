package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Outro cálculo pedido com a pergunta do laudo ainda aberta. No emulador (08/12/2026), "quanto calcário preciso no
 * talhão 01?" mostrou os laudos em botões e, em seguida, "e gesso, precisa?" voltou só em texto: "escolha o laudo para
 * a calagem primeiro, depois calculo os dois juntos", sem chamar ferramenta e prometendo o que o botão não faz.
 */
class SoilCalculationWorkerFollowUpPromptTest {

    @Test
    void anotherCalculation_whileAChoiceIsOpen_runsItsToolNow_withTheFieldOfTheConversation() {
        assertThat(SoilCalculationWorker.SYSTEM_PROMPT)
                .contains("\"e gesso?\"")
                .contains("call that calculation's tool now")
                .contains("field of the previous request");
    }

    @Test
    void neverPromisesToCalculateLater() {
        assertThat(SoilCalculationWorker.SYSTEM_PROMPT).contains("Never promise to calculate later");
    }
}
