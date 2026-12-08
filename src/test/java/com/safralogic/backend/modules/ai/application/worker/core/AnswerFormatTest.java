package com.safralogic.backend.modules.ai.application.worker.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * A regra comum de formato é uma fonte só: todo especialista que responde à pessoa a recebe igual, depois das
 * instruções próprias (que vencem quando definem uma estrutura fixa).
 */
class AnswerFormatTest {

    @Test
    void withRule_anyPrompt_keepsThePromptAndAppendsTheRuleOnce() {
        String prompt = AnswerFormat.withRule("You are the field specialist.");

        assertThat(prompt).startsWith("You are the field specialist.").endsWith(AnswerFormat.RULE);
        assertThat(prompt.split(java.util.regex.Pattern.quote(AnswerFormat.RULE), -1)).hasSize(2);
    }

    @Test
    void rule_formatContract_coversWhatTheChatDrawsWell() {
        assertThat(AnswerFormat.RULE)
                .contains("first line")
                .contains("## Fontes")
                .contains("table")
                .contains("1.234,5")
                .contains("unit")
                .contains("own instructions")
                .contains("marker or a fixed text");
    }

    /** "Tudo está em ordem!" (alertas, 08/12/2026): a voz do produto é direta, sem exclamação, em toda rota. */
    @Test
    void rule_voice_forbidsExclamationMarks() {
        assertThat(AnswerFormat.RULE).contains("No exclamation marks");
    }

    /** A rota do portal ("/estoque") não serve a quem lê: nem no app, nem como código cinza no portal. */
    @Test
    void rule_screens_areNamedNeverGivenAsARoute() {
        assertThat(AnswerFormat.RULE).contains("Never write a portal route or path");
    }
}
