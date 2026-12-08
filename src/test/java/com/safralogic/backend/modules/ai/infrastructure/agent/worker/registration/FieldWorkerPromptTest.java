package com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 07/12: "cadastre um talhão novo" pediu quatro dados e fechou com "Em qual fazenda deseja cadastrar?" em texto. O
 * prompt dizia, ao mesmo tempo, que a fazenda vinha em botões e que era obrigatória e devia ser pedida junto com o
 * resto. Em texto só se pedem a identificação e a área; a fazenda chega pelos botões da ferramenta.
 */
class FieldWorkerPromptTest {

    @Test
    void prompt_missingData_asksInTextOnlyForTheIdentificationAndTheArea() {
        assertThat(FieldWorker.SYSTEM_PROMPT)
                .contains("Ask in text ONLY for what is missing among identification and area")
                .doesNotContain("Request ALL missing fields at once");
    }

    @Test
    void prompt_neverAsksForTheFarmInText_theToolShowsTheFarmsAsButtons() {
        assertThat(FieldWorker.SYSTEM_PROMPT)
                .contains("NEVER ask in text which farm")
                .contains("call createField WITHOUT farmName")
                .doesNotContain("| Nome da fazenda | Sim |");
    }

    @Test
    void prompt_cropAndSoilAreOptional_neverDemanded() {
        assertThat(FieldWorker.SYSTEM_PROMPT)
                .contains("currentCrop and soilType are optional");
    }
}
