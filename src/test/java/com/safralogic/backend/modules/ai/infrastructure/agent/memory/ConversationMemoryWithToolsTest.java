package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.tool.annotation.Tool;

import reactor.core.publisher.Flux;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/** A memória real com ferramentas no meio: o retorno da ferramenta leva o pedido, e a janela guarda turnos inteiros. */
class ConversationMemoryWithToolsTest {

    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(new ConversationSessionConfig().conversationSessionRepository(Clock.systemUTC()))
            .build();

    /** Cada pergunta faz o modelo chamar a ferramenta uma vez e só então responder, como o laço de ferramentas. */
    private static final class ToolUsingModel implements ChatModel {

        final List<Prompt> prompts = new ArrayList<>();

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o chat é em streaming");
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            prompts.add(prompt);
            List<Message> messages = prompt.getInstructions();
            boolean toolAnswered = messages.get(messages.size() - 1) instanceof ToolResponseMessage;
            AssistantMessage reply = toolAnswered
                    ? new AssistantMessage("r" + prompts.size())
                    : AssistantMessage.builder().content("")
                            .toolCalls(List.of(new AssistantMessage.ToolCall("t" + prompts.size(), "function",
                                    "lookup", "{\"q\":\"x\"}")))
                            .build();
            return Flux.just(new ChatResponse(List.of(new Generation(reply))));
        }
    }

    private static final class Lookup {

        @Tool(description = "consulta")
        String lookup(String q) {
            return "achei " + q;
        }
    }

    private List<Message> ask(ToolUsingModel model, String question) {
        ChatClient.builder(model)
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessions, DocumentMaskingFixtures.advisor()))
                .build()
                .prompt()
                .user(question)
                .tools(new Lookup())
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "u1"))
                .stream()
                .content()
                .collectList()
                .block();
        // o primeiro prompt desta pergunta é o que traz o histórico; o segundo, o do retorno da ferramenta
        return model.prompts.get(model.prompts.size() - 2).getInstructions();
    }

    private static List<Message> toolReturnPrompt(ToolUsingModel model) {
        return model.prompts.get(model.prompts.size() - 1).getInstructions();
    }

    @Test
    void toolReturn_promptLevaOPedidoDeFerramentaAntesDoResultado() {
        ToolUsingModel model = new ToolUsingModel();
        ask(model, "p1");
        ask(model, "p2");

        List<Message> prompt = toolReturnPrompt(model);

        Message result = prompt.get(prompt.size() - 1);
        Message call = prompt.get(prompt.size() - 2);
        assertThat(result).isInstanceOf(ToolResponseMessage.class);
        assertThat(call).isInstanceOf(AssistantMessage.class);
        assertThat(((AssistantMessage) call).getToolCalls()).extracting(AssistantMessage.ToolCall::id)
                .containsExactlyElementsOf(((ToolResponseMessage) result).getResponses().stream()
                        .map(ToolResponseMessage.ToolResponse::id).toList());
    }

    @Test
    void window_conversationWithTools_devolveTurnosInteirosDasUltimas10Trocas() {
        ToolUsingModel model = new ToolUsingModel();
        for (int i = 1; i <= 25; i++) {
            ask(model, "p" + i);
        }

        List<Message> prompt = ask(model, "p26");

        // 10 trocas com ferramenta (4 eventos cada) cabem nos 40 da janela, mais a pergunta atual
        assertThat(prompt).hasSize(ConversationMemoryAdvisors.WINDOW + 1);
        assertThat(prompt.get(0).getText()).isEqualTo("p16");
        assertThat(prompt.get(prompt.size() - 1).getText()).isEqualTo("p26");
        for (int i = 0; i < prompt.size(); i++) {
            if (prompt.get(i) instanceof ToolResponseMessage) {
                assertThat(prompt.get(i - 1)).isInstanceOfSatisfying(AssistantMessage.class,
                        call -> assertThat(call.hasToolCalls()).isTrue());
            }
        }
    }
}
