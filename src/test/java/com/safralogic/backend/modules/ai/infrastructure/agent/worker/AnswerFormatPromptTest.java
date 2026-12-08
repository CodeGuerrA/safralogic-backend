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

import com.safralogic.backend.modules.ai.application.worker.core.AnswerFormat;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

import reactor.core.publisher.Flux;

/**
 * Todo especialista que responde à pessoa leva ao modelo a mesma regra de formato, da fonte única: é o que deixa a
 * saída do chat igual de rota para rota (primeira linha que responde, tabela com unidade, "Fontes" no fim).
 */
class AnswerFormatPromptTest {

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

    private final Map<String, Function<ChatClient, Flux<String>>> everySpecialist = Map.of(
            "farm", client -> new FarmWorker(client, bus).answer("liste", "u1"),
            "field", client -> new FieldWorker(client, bus).answer("liste", "u1"),
            "producer", client -> new ProducerWorker(client, bus).answer("liste", "u1"),
            "operation", client -> new OperationWorker(client, bus, Clock.systemUTC()).answer("liste", "u1"),
            "visit", client -> new VisitWorker(client, bus, Clock.systemUTC()).answer("liste", "u1"),
            "soilAnalysis", client -> new SoilAnalysisWorker(client, bus, (conversationId, question, shownText) -> { }).answer("liste", "u1"),
            "season", client -> new SeasonWorker(client, bus, (conversationId, question, shownText) -> { }).answer("resultado", "u1"),
            "soilCalculation", client -> new SoilCalculationWorker(client, bus, (conversationId, question, shownText) -> { }, Clock.systemUTC()).answer("calcule", "u1"),
            "simpleAgro", client -> new SimpleAgroWorker(client, bus, List.of()).answer("ferrugem na soja", "u1"));

    @Test
    void everySpecialist_sendsTheCommonAnswerFormatRuleOnce() {
        everySpecialist.forEach((name, worker) -> {
            SystemPromptCapture model = new SystemPromptCapture();
            worker.apply(ChatClient.create(model)).collectList().block();

            assertThat(model.systemText).as(name).contains(AnswerFormat.RULE).doesNotContain("{outOfScopeRule}");
            assertThat(model.systemText.indexOf(AnswerFormat.RULE)).as(name)
                    .isEqualTo(model.systemText.lastIndexOf(AnswerFormat.RULE));
        });
    }
}
