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
 * faz o papel da ferramenta no meio do stream, escrevendo no canal do requestId que o worker lhe passa.
 */
class WorkerToolEventStreamTest {

    private static final String START = "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}";
    private static final String DONE = "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}";

    /** O turno do modelo antes da ferramenta e o turno depois dela, cada um fatiado em dois pedaços. */
    private static final List<String> TURN_BEFORE_TOOL = List.of("Vou criar ", "a fazenda.");
    private static final List<String> TURN_AFTER_TOOL = List.of("Fazenda Esperança ", "criada com sucesso.");
    private static final String BREAK = ChatEvents.PARAGRAPH_BREAK;

    private final ToolCallEventBus bus = new ToolCallEventBus();

    private final class FakeModel implements ChatModel {
        private final Consumer<String> toolRunningBetweenTurns;
        private final boolean failsAfterFirstChunk;
        private String seenRequestId;

        FakeModel(Consumer<String> toolRunningBetweenTurns, boolean failsAfterFirstChunk) {
            this.toolRunningBetweenTurns = toolRunningBetweenTurns;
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
                    ? Flux.concat(Flux.just(TURN_BEFORE_TOOL.get(0)), Flux.error(new IllegalStateException("boom")))
                    : Flux.concat(
                            Flux.fromIterable(TURN_BEFORE_TOOL),
                            Flux.defer(() -> {
                                toolRunningBetweenTurns.accept(seenRequestId);
                                return Flux.<String>empty();
                            }),
                            Flux.fromIterable(TURN_AFTER_TOOL));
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
            "soilAnalysis", client -> new SoilAnalysisWorker(client, bus).answer("liste", "u1"),
            "simpleAgro", client -> new SimpleAgroWorker(client, bus).answer("dúvida", "u1"));

    @Test
    void everyWorker_emitsTheSlicedTextAndTheToolEventsEachInItsOwnOrder() {
        workers.forEach((name, worker) -> {
            List<String> out = collected(worker.apply(ChatClient.create(modelWithToolRunning())));

            // A mistura de texto e eventos depende de quem chega primeiro ao merge; cada lado mantém a sua ordem.
            // O separador depende de quem chega primeiro ao merge (coberto em ToolCallEventBusTurnBreaksTest);
            // aqui só o conteúdo: tirado o separador, o texto é o do modelo, na ordem dele.
            assertThat(out.stream().filter(c -> !c.startsWith("{\"event\"")).map(c -> c.replace(BREAK, "")).toList())
                    .as(name).isEqualTo(List.of("Vou criar ", "a fazenda.", "Fazenda Esperança ", "criada com sucesso."));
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
                    .as(name).hasSize(6);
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
        assertThat(collected(workers.get("simpleAgro").apply(ChatClient.create(failing))))
                .last().asString().endsWith("\n\n**Erro de conexão:** Houve uma falha ao processar sua dúvida agronômica.");
    }
}
