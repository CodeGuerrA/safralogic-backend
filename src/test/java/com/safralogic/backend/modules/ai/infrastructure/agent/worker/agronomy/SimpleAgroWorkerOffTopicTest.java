package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Pergunta que não é de lavoura nem da plataforma. No emulador (08/12/2026), "qual a capital da frança?" voltou com
 * "Paris é a capital da França.", da memória do modelo, contra a própria regra do assistente ("NUNCA responda a partir
 * da memória de treinamento").
 */
class SimpleAgroWorkerOffTopicTest {

    private final String prompt = SimpleAgroWorker.systemPrompt(List.of());

    @Test
    void offTopicQuestion_getsTheFixedSentence_withoutAnsweringIt() {
        assertThat(prompt).contains("PERGUNTA FORA DO ASSUNTO")
                .contains(SimpleAgroWorker.OFF_TOPIC_ANSWER)
                .contains("NÃO responda o conteúdo");
    }

    @Test
    void offTopicAnswer_skipsTheFinalAgrofitLine() {
        String finalLine = prompt.substring(prompt.indexOf("━━ LINHA FINAL OBRIGATÓRIA ━━"));

        assertThat(finalLine).contains("PERGUNTA FORA DO ASSUNTO");
    }

    @Test
    void offTopicAnswer_isPlain_withoutExclamation() {
        assertThat(SimpleAgroWorker.OFF_TOPIC_ANSWER).isNotBlank().doesNotContain("!");
    }
}
