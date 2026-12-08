package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.shared.util.BrazilDateTime;

import reactor.core.publisher.Flux;

/**
 * 07/12/2026: "dá para plantar amanhã no talhão 01" respondeu "Amanhã seria em 2025?". O prompt não tinha a data de
 * hoje e mandava perguntar o ano. A data vem do relógio de Brasília, e "amanhã" se resolve contra ela.
 */
class SoilCalculationWorkerDatePromptTest {

    /** 07/12/2026, 22h em Brasília: já é dia 8 em UTC, e "hoje" tem de continuar sendo dia 7. */
    private static final Clock LATE_EVENING = Clock.fixed(Instant.parse("2026-12-08T01:00:00Z"), BrazilDateTime.ZONE);

    private static final class SystemPromptCapture implements ChatModel {
        private String systemText;

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o worker usa stream");
        }

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            systemText = prompt.getSystemMessage().getText();
            return Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("ok")))));
        }
    }

    private String systemPrompt() {
        SystemPromptCapture model = new SystemPromptCapture();
        new SoilCalculationWorker(ChatClient.create(model), new ToolCallEventBus(),
                (conversationId, question, shownText) -> { }, LATE_EVENING)
                .answer("da para plantar amanha no talhao 01", "u1").collectList().block();
        return model.systemText;
    }

    @Test
    void prompt_carriesTodayInBrasilia() {
        assertThat(systemPrompt()).contains("TODAY: 2026-12-07").doesNotContain("{currentDate}");
    }

    @Test
    void prompt_resolvesRelativeDatesAgainstToday_insteadOfAskingTheYear() {
        assertThat(systemPrompt())
                .contains("\"amanhã\" is the day after TODAY")
                .contains("NEVER ask the year")
                .doesNotContain("if the user did not say the year, ask");
    }
}
