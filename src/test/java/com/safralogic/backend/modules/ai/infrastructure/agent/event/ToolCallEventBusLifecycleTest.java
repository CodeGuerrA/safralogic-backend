package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

/** O canal de uma requisição se fecha em qualquer fim (texto, erro, aba fechada) e depois dele nada se propõe. */
class ToolCallEventBusLifecycleTest {

    private final ToolCallEventBus bus = new ToolCallEventBus();

    private static PendingAction proposal() {
        return PendingAction.proposal("kc-dono", "kc-dono", ActionType.CREATE, List.of("x"), null,
                () -> ActionResult.saved("ok", null), java.time.Instant.parse("2026-11-16T12:00:00Z"),
                Duration.ofMinutes(10));
    }

    private String requestIdOf(AtomicReference<String> holder, Flux<String> stream) {
        stream.collectList().onErrorReturn(List.of()).block();
        return holder.get();
    }

    @Test
    void afterTheTextEnds_theMarkIsClearedAndNothingMoreIsProposed() {
        AtomicReference<String> id = new AtomicReference<>();
        String requestId = requestIdOf(id, bus.streamWithToolEvents(rid -> {
            id.set(rid);
            bus.submit(rid, ToolCallEventBusLifecycleTest::proposal);
            return Flux.just("texto");
        }, e -> "erro"));

        assertThat(bus.proposalAlreadyMade(requestId)).isFalse();
        assertThat(bus.isFinished(requestId)).isTrue();
    }

    @Test
    void afterAnError_theChannelIsClosedToo() {
        AtomicReference<String> id = new AtomicReference<>();
        String requestId = requestIdOf(id, bus.streamWithToolEvents(rid -> {
            id.set(rid);
            bus.submit(rid, ToolCallEventBusLifecycleTest::proposal);
            return Flux.error(new IllegalStateException("falhou"));
        }, e -> "erro"));

        assertThat(bus.proposalAlreadyMade(requestId)).isFalse();
        assertThat(bus.isFinished(requestId)).isTrue();
    }

    @Test
    void whenTheTabCloses_theCancelClosesTheChannel() {
        AtomicReference<String> id = new AtomicReference<>();
        Sinks.Many<String> never = Sinks.many().unicast().onBackpressureBuffer();
        var subscription = bus.streamWithToolEvents(rid -> {
            id.set(rid);
            bus.submit(rid, ToolCallEventBusLifecycleTest::proposal);
            return never.asFlux();
        }, e -> "erro").subscribe();
        assertThat(bus.proposalAlreadyMade(id.get())).isTrue();

        subscription.dispose();

        assertThat(bus.proposalAlreadyMade(id.get())).isFalse();
        assertThat(bus.isFinished(id.get())).isTrue();
    }

    @Test
    void aToolStillRunningAfterTheEnd_proposesNothingAndLeavesNoMark() {
        AtomicReference<String> id = new AtomicReference<>();
        requestIdOf(id, bus.streamWithToolEvents(rid -> {
            id.set(rid);
            return Mono.just("texto").flux();
        }, e -> "erro"));

        assertThat(bus.submit(id.get(), () -> {
            throw new AssertionError("nada deve ser guardado depois do fim");
        })).isEqualTo(ToolCallEventBus.Submission.ENDED);

        // Sem a marca "já propôs": o id não fica no conjunto para sempre.
        assertThat(bus.proposalAlreadyMade(id.get())).isFalse();
        ToolCalls.track(bus, id.get(), AssistantTool.CREATE_FARM, call -> {
            assertThat(Proposals.refuseSecond(bus, id.get(), call)).isEqualTo(Proposals.REQUEST_ENDED);
            return null;
        });
    }
}
