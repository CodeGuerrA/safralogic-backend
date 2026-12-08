package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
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
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;

import reactor.core.publisher.Flux;

/**
 * Pedido de duas contas no mesmo turno ("calagem e gessagem"): o modelo chama as duas ferramentas de resposta direta
 * numa rodada só, e o Spring AI devolve um resultado por ferramenta. A pessoa recebe os dois, não só o primeiro
 * (defeito visto com o modelo real em 25/11/2026: a adubação pedida sumia atrás da calagem repetida).
 */
class SoilCalculationWorkerDirectToolsTest {

    /** Duas ferramentas de resposta direta, como as do especialista. */
    static final class DirectTools {

        @Tool(description = "calagem", returnDirect = true)
        String calculateLiming(String fieldName) {
            return "Calagem do " + fieldName;
        }

        @Tool(description = "gessagem", returnDirect = true)
        String calculateGypsum(String fieldName) {
            return "Gessagem do " + fieldName;
        }
    }

    /** As duas contas antes da escolha do laudo: cada uma devolve a mesma lista, em texto puro como as de verdade. */
    static final class SameChoiceTools {

        @Tool(description = "calagem", returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
        String calculateLiming(String fieldName) {
            return "Qual laudo do " + fieldName + "?";
        }

        @Tool(description = "gessagem", returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
        String calculateGypsum(String fieldName) {
            return "Qual laudo do " + fieldName + "?";
        }
    }

    /** O modelo pede as duas ferramentas na mesma rodada; a resposta direta encerra o laço sem voltar a ele. */
    private static final class TwoToolCallsModel implements ChatModel {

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
            AssistantMessage calls = AssistantMessage.builder().content("")
                    .toolCalls(List.of(
                            new AssistantMessage.ToolCall("t1", "function", "calculateLiming",
                                    "{\"fieldName\":\"Talhão 01\"}"),
                            new AssistantMessage.ToolCall("t2", "function", "calculateGypsum",
                                    "{\"fieldName\":\"Talhão 01\"}")))
                    .build();
            return Flux.just(new ChatResponse(List.of(new Generation(calls))));
        }
    }

    /** O rascunho do modelo vazado em 25/11/2026, longo o bastante para passar do corte do anúncio. */
    static final String DRAFT = "Wait - let me check the flow. The tool first asks for the report, then the layer "
            + "(if more than one), then the method. I called without report/layer/method, the tool asked for the "
            + "report, user said \"2\". Now I need to call again with report=\"2\", and the tool will ask for "
            + "layer or method next.";

    /** O modelo escreve o rascunho em pedaços e depois chama a ferramenta de resposta direta. */
    private static final class DraftThenToolModel implements ChatModel {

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
            AssistantMessage call = AssistantMessage.builder().content("")
                    .toolCalls(List.of(new AssistantMessage.ToolCall("t1", "function", "calculateLiming",
                            "{\"fieldName\":\"Talhão 01\"}")))
                    .build();
            return Flux.just(text(DRAFT.substring(0, 150)), text(DRAFT.substring(150)),
                    new ChatResponse(List.of(new Generation(call))));
        }
    }

    /** O modelo só escreve: pergunta algo à pessoa sem chamar ferramenta. */
    private static final class QuestionOnlyModel implements ChatModel {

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
            return Flux.just(text("Qual a produtividade "), text("esperada, em sacas por hectare?"));
        }
    }

    private static ChatResponse text(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }

    private static String shown(ChatClient agent, String message) {
        return String.join("", new SoilCalculationWorker(agent, new ToolCallEventBus(),
                (conversationId, question, shownText) -> { }, Clock.systemUTC())
                .answer(message, "u1")
                .filter(chunk -> !chunk.startsWith("{\"event\""))
                .collectList().block());
    }

    @Test
    void answer_modelDraftBeforeTheToolCall_showsOnlyTheToolResult() {
        ChatClient agent = ChatClient.builder(new DraftThenToolModel()).defaultTools(new DirectTools()).build();

        assertThat(shown(agent, "2")).contains("Calagem do Talhão 01").doesNotContain("Wait", "report");
    }

    @Test
    void answer_modelAsksWithoutCallingATool_showsTheQuestion() {
        ChatClient agent = ChatClient.builder(new QuestionOnlyModel()).defaultTools(new DirectTools()).build();

        assertThat(shown(agent, "calcule a adubação do Talhão 01"))
                .isEqualTo("Qual a produtividade esperada, em sacas por hectare?");
    }

    @Test
    void answer_twoDirectToolsInOneRound_showsBothResults() {
        ChatClient agent = ChatClient.builder(new TwoToolCallsModel()).defaultTools(new DirectTools()).build();

        String text = String.join("", new SoilCalculationWorker(agent, new ToolCallEventBus(), (conversationId, question, shownText) -> { }, Clock.systemUTC())
                .answer("calagem e gessagem do Talhão 01", "u1")
                .filter(chunk -> !chunk.startsWith("{\"event\""))
                .collectList().block());

        assertThat(text).contains("Calagem do Talhão 01").contains("Gessagem do Talhão 01");
        assertThat(text.indexOf("Calagem")).isLessThan(text.indexOf("Gessagem"));
    }

    @Test
    void answer_twoDirectToolsAskingTheSameReport_showsTheListOnce() {
        ChatClient agent = ChatClient.builder(new TwoToolCallsModel()).defaultTools(new SameChoiceTools()).build();

        String text = String.join("", new SoilCalculationWorker(agent, new ToolCallEventBus(),
                (conversationId, question, shownText) -> { }, Clock.systemUTC())
                .answer("calagem e gessagem do Talhão 01", "u1")
                .filter(chunk -> !chunk.startsWith("{\"event\""))
                .collectList().block());

        assertThat(text).isEqualTo("Qual laudo do Talhão 01?");
    }
}
