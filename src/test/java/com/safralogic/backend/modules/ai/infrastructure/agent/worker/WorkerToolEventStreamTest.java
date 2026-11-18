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

import reactor.core.publisher.Flux;

/**
 * O que o front recebe de cada worker de chat: o texto do modelo, do jeito que o modelo o fatiou, e os
 * eventos das ferramentas, na ordem em que acontecem. O modelo é um dublê (nenhuma chamada paga) que
 * faz o papel da ferramenta no meio do stream, escrevendo no canal do requestId que o worker lhe passa.
 */
class WorkerToolEventStreamTest {

    private static final String START = "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}";
    private static final String DONE = "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}";

    /** Texto fatiado no meio da frase de sucesso, com a ferramenta rodando entre dois pedaços. */
    private static final List<String> SLICED_TEXT = List.of("Fazenda Espe", "rança cri", "ada com suc", "esso.");

    private final ToolCallEventBus bus = new ToolCallEventBus();

    private final class FakeModel implements ChatModel {
        private final Consumer<String> toolRunningInTheMiddle;
        private final boolean failsAfterFirstChunk;
        private String seenRequestId;

        FakeModel(Consumer<String> toolRunningInTheMiddle, boolean failsAfterFirstChunk) {
            this.toolRunningInTheMiddle = toolRunningInTheMiddle;
            this.failsAfterFirstChunk = failsAfterFirstChunk;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o worker de chat usa stream");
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
                    ? Flux.concat(Flux.just(SLICED_TEXT.get(0)), Flux.error(new IllegalStateException("boom")))
                    : Flux.concat(
                            Flux.just(SLICED_TEXT.get(0), SLICED_TEXT.get(1)),
                            Flux.defer(() -> {
                                toolRunningInTheMiddle.accept(seenRequestId);
                                return Flux.<String>empty();
                            }),
                            Flux.just(SLICED_TEXT.get(2), SLICED_TEXT.get(3)));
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
            assertThat(out.stream().filter(c -> !c.startsWith("{\"event\"")).toList()).as(name).isEqualTo(SLICED_TEXT);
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
                .containsExactly("Fazenda Espe", "Erro ao processar cadastro de fazenda. Tente novamente em instantes.");
        assertThat(collected(workers.get("field").apply(ChatClient.create(failing))))
                .last().isEqualTo("Erro ao processar cadastro de talhão. Tente novamente em instantes.");
        assertThat(collected(workers.get("producer").apply(ChatClient.create(failing))))
                .last().isEqualTo("Erro ao processar cadastro. Tente novamente em instantes.");
        assertThat(collected(workers.get("operation").apply(ChatClient.create(failing))))
                .last().isEqualTo("Erro ao buscar operações. Tente novamente em instantes.");
        assertThat(collected(workers.get("soilAnalysis").apply(ChatClient.create(failing))))
                .last().isEqualTo("Erro ao consultar análises de solo. Tente novamente em instantes.");
        assertThat(collected(workers.get("simpleAgro").apply(ChatClient.create(failing))))
                .last().isEqualTo("\n\n⚠️ **Erro de Conexão:** Houve uma falha ao processar sua dúvida agronômica.");
    }
}
