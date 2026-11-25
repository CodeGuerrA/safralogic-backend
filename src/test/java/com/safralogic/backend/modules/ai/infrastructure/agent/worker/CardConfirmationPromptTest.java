package com.safralogic.backend.modules.ai.infrastructure.agent.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import com.safralogic.backend.modules.ai.application.worker.core.CardConfirmation;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

import reactor.core.publisher.Flux;

/**
 * Os especialistas que preparam mudanças levam ao modelo a regra única da confirmação pelo cartão, já no lugar do
 * marcador: um prompt que chegasse com o marcador cru deixaria o modelo sem a regra (e foi sem ela que o de visitas
 * passou a dizer "no cartão acima").
 */
class CardConfirmationPromptTest {

    private final ToolCallEventBus bus = new ToolCallEventBus();

    /** Dublê do modelo: guarda o texto de sistema que recebeu e responde uma linha. */
    private static final class SystemPromptCapture implements ChatModel {
        private String systemText;

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o worker de chat usa stream");
        }

        /** Desde o Spring AI 2.0 o ChatClient parte de getOptions(); opções que aceitam ferramenta, como as do modelo real. */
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

    private final Map<String, Function<ChatClient, Flux<String>>> workersThatPrepareChanges = Map.of(
            "farm", client -> new FarmWorker(client, bus).answer("cadastre", "u1"),
            "field", client -> new FieldWorker(client, bus).answer("cadastre", "u1"),
            "producer", client -> new ProducerWorker(client, bus).answer("cadastre", "u1"),
            "operation", client -> new OperationWorker(client, bus, Clock.systemUTC()).answer("agende", "u1"),
            "visit", client -> new VisitWorker(client, bus, Clock.systemUTC()).answer("marque", "u1"));

    @Test
    void everyWorkerThatPreparesChanges_sendsTheCardRuleInPlaceOfItsMarker() {
        workersThatPrepareChanges.forEach((name, worker) -> {
            SystemPromptCapture model = new SystemPromptCapture();
            worker.apply(ChatClient.create(model)).collectList().block();

            assertThat(model.systemText).as(name)
                    .contains(CardConfirmation.RULE)
                    .doesNotContain(CardConfirmation.PLACEHOLDER)
                    .doesNotContain(OutOfScope.PLACEHOLDER);
        });
    }
}
