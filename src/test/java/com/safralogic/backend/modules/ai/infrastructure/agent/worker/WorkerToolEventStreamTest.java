package com.safralogic.backend.modules.ai.infrastructure.agent.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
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

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.application.event.ChatEvents;

import reactor.core.publisher.Flux;

/**
 * O que o front recebe de cada worker de chat: o texto do modelo, do jeito que o modelo o fatiou, e os
 * eventos das ferramentas, na ordem em que acontecem. O modelo é um dublê (nenhuma chamada paga) que
 * chama a ferramenta antes de responder, escrevendo no canal do requestId que o worker lhe passa.
 *
 * <p>A ferramenta roda antes do texto de propósito. Com um turno de anúncio antes da ferramenta, o resultado
 * dependia de uma corrida: o ChatClient entrega o texto depois de um salto assíncrono interno, e os eventos
 * às vezes chegavam antes do anúncio (que então era cortado inteiro, pela metade ou mantido). Em 200 rodadas
 * medidas em 25/11/2026: 198 com o anúncio mantido, 1 intercalada, 1 com a metade ("a fazenda."). O corte do
 * anúncio é coberto, sem corrida, em ToolCallEventBusAnnouncementTest e ToolCallEventBusOrderTest.
 */
class WorkerToolEventStreamTest {

    private static final String START = "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}";
    private static final String DONE = "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}";

    /** A resposta do modelo depois da ferramenta, fatiada em quatro pedaços. */
    private static final List<String> ANSWER =
            List.of("Vou criar ", "a fazenda.", "Fazenda Esperança ", "criada com sucesso.");
    private static final String BREAK = ChatEvents.PARAGRAPH_BREAK;

    private final ToolCallEventBus bus = new ToolCallEventBus();

    private final class FakeModel implements ChatModel {
        private final Consumer<String> toolRunningFirst;
        private final boolean failsAfterFirstChunk;
        private String seenRequestId;

        FakeModel(Consumer<String> toolRunningFirst, boolean failsAfterFirstChunk) {
            this.toolRunningFirst = toolRunningFirst;
            this.failsAfterFirstChunk = failsAfterFirstChunk;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o worker de chat usa stream");
        }

        /** Desde o Spring AI 2.0 o ChatClient parte de getOptions(); sem opções de ferramenta, o toolContext é recusado. */
        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            Map<String, Object> toolContext = ((ToolCallingChatOptions) prompt.getOptions()).getToolContext();
            seenRequestId = (String) toolContext.get("requestId");
            Flux<String> text = failsAfterFirstChunk
                    ? Flux.concat(Flux.just(ANSWER.get(0)), Flux.error(new IllegalStateException("boom")))
                    : Flux.concat(
                            Flux.defer(() -> {
                                toolRunningFirst.accept(seenRequestId);
                                return Flux.<String>empty();
                            }),
                            Flux.fromIterable(ANSWER));
            return text.map(c -> new ChatResponse(List.of(new Generation(new AssistantMessage(c)))));
        }
    }

    private FakeModel modelWithToolRunning() {
        return new FakeModel(id -> {
            bus.emit(id, START);
            bus.emit(id, DONE);
        }, false);
    }

    private static List<String> collected(Flux<String> stream) {
        return stream.collectList().block();
    }

    private final Map<String, Function<ChatClient, Flux<String>>> workers = Map.of(
            "farm", client -> new FarmWorker(client, bus).answer("cadastre", "u1"),
            "field", client -> new FieldWorker(client, bus).answer("cadastre", "u1"),
            "producer", client -> new ProducerWorker(client, bus).answer("cadastre", "u1"),
            "operation", client -> new OperationWorker(client, bus, Clock.systemUTC()).answer("liste", "u1"),
            "soilAnalysis", client -> new SoilAnalysisWorker(client, bus, (conversationId, question, shownText) -> { }).answer("liste", "u1"),
            "soilCalculation", client -> new SoilCalculationWorker(client, bus, (conversationId, question, shownText) -> { }, Clock.systemUTC()).answer("calcule", "u1"),
            "simpleAgro", client -> new SimpleAgroWorker(client, bus, List.of()).answer("dúvida", "u1"));

    /**
     * O especialista de cálculos guarda o texto do modelo até saber se uma ferramenta respondeu (o rascunho do modelo
     * não vai para o chat): sem ferramenta de resposta direta, o texto sai inteiro, num pedaço só, no fim.
     */
    private static final java.util.Set<String> HOLDS_MODEL_TEXT = java.util.Set.of("soilCalculation");

    private static List<String> expectedText(String worker) {
        return HOLDS_MODEL_TEXT.contains(worker) ? List.of(String.join("", ANSWER)) : ANSWER;
    }

    @Test
    void everyWorker_emitsTheSlicedTextAndTheToolEventsEachInItsOwnOrder() {
        workers.forEach((name, worker) -> {
            List<String> out = collected(worker.apply(ChatClient.create(modelWithToolRunning())));

            // O separador entre turnos é coberto em ToolCallEventBusTurnBreaksTest; aqui só o conteúdo:
            // tirado o separador, o texto é o do modelo, na ordem dele.
            assertThat(out.stream().filter(c -> !c.startsWith("{\"event\"")).map(c -> c.replace(BREAK, "")).toList())
                    .as(name).isEqualTo(expectedText(name));
            assertThat(out.stream().filter(c -> c.startsWith("{\"event\"")).toList()).as(name)
                    .containsExactly(START, DONE);
        });
    }

    @Test
    void everyWorker_streamEndsWhenTheTextEnds_soTheEventChannelWasClosed() {
        workers.forEach((name, worker) -> {
            FakeModel model = modelWithToolRunning();

            // O merge só termina se o canal de eventos fechar: block() devolver já prova o fechamento.
            assertThat(worker.apply(ChatClient.create(model)).collectList().block(java.time.Duration.ofSeconds(5)))
                    .as(name).hasSize(2 + expectedText(name).size());
            assertThat(model.seenRequestId).as(name).isNotBlank();
        });
    }

    @Test
    void modelFailure_becomesAFixedUserMessageAndTheStreamStillEnds() {
        List<String> byWorker = workers.entrySet().stream()
                .map(e -> collected(e.getValue().apply(ChatClient.create(new FakeModel(id -> { }, true)))))
                .map(out -> out.get(out.size() - 1))
                .toList();

        assertThat(byWorker).allSatisfy(last -> assertThat(last).doesNotContain("boom"));
    }

    @Test
    void fixedErrorMessages_perWorker() {
        FakeModel failing = new FakeModel(id -> { }, true);
        assertThat(collected(workers.get("farm").apply(ChatClient.create(failing))))
                .containsExactly("Vou criar Erro ao processar cadastro de fazenda. Tente novamente em instantes.");
        assertThat(collected(workers.get("field").apply(ChatClient.create(failing))))
                .last().asString().endsWith("Erro ao processar cadastro de talhão. Tente novamente em instantes.");
        assertThat(collected(workers.get("producer").apply(ChatClient.create(failing))))
                .last().asString().endsWith("Erro ao processar cadastro. Tente novamente em instantes.");
        assertThat(collected(workers.get("operation").apply(ChatClient.create(failing))))
                .last().asString().endsWith("Erro ao buscar operações. Tente novamente em instantes.");
        assertThat(collected(workers.get("soilAnalysis").apply(ChatClient.create(failing))))
                .last().asString().endsWith("Erro ao consultar análises de solo. Tente novamente em instantes.");
        assertThat(collected(workers.get("soilCalculation").apply(ChatClient.create(failing))))
                .last().asString().endsWith("Erro ao calcular a partir do laudo do solo. Tente novamente em instantes.");
        assertThat(collected(workers.get("simpleAgro").apply(ChatClient.create(failing))))
                .last().asString().endsWith("\n\n**Erro de conexão:** Houve uma falha ao processar sua dúvida agronômica.");
    }
}
