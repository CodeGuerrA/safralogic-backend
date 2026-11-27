package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

/**
 * O barramento preserva a ordem em que texto e eventos chegam a ele: o texto produzido antes da ferramenta nunca
 * é ultrapassado pelos eventos dela, na mesma thread ou em outra. Fixa o comportamento depois do teste intermitente
 * de 25/11/2026, cuja causa era o salto assíncrono do ChatClient antes do texto, e não o merge daqui.
 */
class ToolCallEventBusOrderTest {

    private static final String START = "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}";
    private static final String DONE = "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}";

    private final ToolCallEventBus bus = new ToolCallEventBus();

    /** Um turno de anúncio, a ferramenta (que emite os eventos no canal do requestId) e o turno da resposta. */
    private Flux<String> modelTurns(String requestId, boolean onAnotherThread) {
        Flux<String> turns = Flux.concat(
                Flux.just("Vou criar ", "a fazenda."),
                Flux.defer(() -> {
                    bus.emit(requestId, START);
                    bus.emit(requestId, DONE);
                    return Flux.<String>empty();
                }),
                Flux.just("Fazenda Esperança ", "criada com sucesso."));
        return onAnotherThread ? turns.subscribeOn(Schedulers.boundedElastic()) : turns;
    }

    private List<String> answer(boolean onAnotherThread) {
        return bus.streamWithToolEvents(id -> modelTurns(id, onAnotherThread), e -> "erro").collectList().block();
    }

    @RepeatedTest(50)
    void streamWithToolEvents_textProducedBeforeTheTool_isNeverOvertakenByItsEvents() {
        assertThat(answer(true)).containsExactly(START, DONE, "Fazenda Esperança ", "criada com sucesso.");
    }

    @Test
    void streamWithToolEvents_sameThread_dropsTheWholeAnnouncementAndKeepsTheAnswer() {
        assertThat(answer(false)).containsExactly(START, DONE, "Fazenda Esperança ", "criada com sucesso.");
    }

    @Test
    void streamWithToolEvents_textFails_theUserMessageComesLastAndTheChannelCloses() {
        AtomicReference<String> seenId = new AtomicReference<>();
        List<String> out = bus.streamWithToolEvents(id -> {
            seenId.set(id);
            return Flux.concat(Flux.just("x".repeat(ToolCallEventBus.ANNOUNCEMENT_LIMIT)),
                    Flux.error(new IllegalStateException("boom")));
        }, e -> "Falhou.").collectList().block();

        assertThat(out).last().isEqualTo("Falhou.");
        assertThat(bus.isFinished(seenId.get())).isTrue();
    }

    /** Duas ferramentas emitindo ao mesmo tempo (threads diferentes) não podem perder evento nenhum. */
    @Test
    void streamWithToolEvents_eventsFromTwoThreadsAtOnce_noneIsLost() {
        int perThread = 5_000;
        List<String> out = bus.streamWithToolEvents(id -> Flux.defer(() -> {
            CountDownLatch start = new CountDownLatch(1);
            Runnable burst = () -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                for (int i = 0; i < perThread; i++) {
                    bus.emit(id, START);
                }
            };
            Thread a = new Thread(burst);
            Thread b = new Thread(burst);
            a.start();
            b.start();
            start.countDown();
            try {
                a.join();
                b.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return Flux.<String>empty();
        }).subscribeOn(Schedulers.boundedElastic()), e -> "erro").collectList().block(Duration.ofSeconds(30));

        assertThat(out).hasSize(2 * perThread);
    }
}
