package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

/**
 * O separador entre o texto de antes e o de depois de uma ferramenta. A regra é testada com sequências fixas (sem
 * tempo e sem merge); a fiação, com tempo virtual.
 */
class ToolCallEventBusTurnBreaksTest {

    private static final String EVENT = "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}";
    private static final String BREAK = ChatEvents.PARAGRAPH_BREAK;

    private static List<String> apply(String... chunks) {
        return ToolCallEventBus.withTurnBreaks(Flux.just(chunks)).collectList().block();
    }

    @Test
    void firstTextAfterAnEvent_getsTheBreak_andTheNextOnesDoNot() {
        assertThat(apply("Vou criar a fazenda.", EVENT, "Pronta ", "agora."))
                .containsExactly("Vou criar a fazenda.", EVENT, BREAK + "Pronta ", "agora.");
    }

    @Test
    void firstTurnEndingInWhitespace_hasNoBreak() {
        assertThat(apply("Vou criar. ", EVENT, "Pronta.")).containsExactly("Vou criar. ", EVENT, "Pronta.");
    }

    @Test
    void secondTurnStartingWithNewline_hasNoBreak() {
        assertThat(apply("Vou criar.", EVENT, "\nPronta.")).containsExactly("Vou criar.", EVENT, "\nPronta.");
    }

    @Test
    void eventBeforeAnyText_hasNoBreak() {
        assertThat(apply(EVENT, "Pronta.")).containsExactly(EVENT, "Pronta.");
    }

    @Test
    void textWithoutAnyEvent_isNeverTouched() {
        assertThat(apply("Fazenda Espe", "rança cri", "ada.")).containsExactly("Fazenda Espe", "rança cri", "ada.");
    }

    @Test
    void emptyChunkAfterTheEvent_doesNotConsumeTheBreak() {
        assertThat(apply("Vou criar.", EVENT, "", "Pronta.")).containsExactly("Vou criar.", EVENT, "", BREAK + "Pronta.");
    }

    @Test
    void emptyChunkBeforeTheFirstText_doesNotCountAsText() {
        assertThat(apply("", EVENT, "Pronta.")).containsExactly("", EVENT, "Pronta.");
    }

    @Test
    void events_arriveIntact_andTwoInARowGiveASingleBreak() {
        assertThat(apply("Vou criar.", EVENT, EVENT, "Pronta."))
                .containsExactly("Vou criar.", EVENT, EVENT, BREAK + "Pronta.");
    }

    @Test
    void textWithTheInvisibleCharacterInFront_countsAsText() {
        String disguised = "\u200B" + EVENT;

        assertThat(apply("Vou criar.", EVENT, disguised, EVENT, "Pronta."))
                .containsExactly("Vou criar.", EVENT, BREAK + disguised, EVENT, BREAK + "Pronta.");
    }

    @Test
    void eachSubscription_startsWithFreshState() {
        Flux<String> stream = ToolCallEventBus.withTurnBreaks(Flux.just("Vou criar.", EVENT, "Pronta."));

        assertThat(stream.collectList().block()).containsExactly("Vou criar.", EVENT, BREAK + "Pronta.");
        assertThat(stream.collectList().block()).containsExactly("Vou criar.", EVENT, BREAK + "Pronta.");
    }

    /**
     * A fiação, sem tempo: o texto do modelo vem de um canal que o teste alimenta à mão, e cada passo (turno,
     * ferramenta, turno) só acontece depois de o anterior ter sido entregue. A ordem é a do teste, não a do merge.
     */
    @Test
    void streamWithToolEvents_appliesTheRule_betweenTheTurnsAndTheToolEvent() {
        ToolCallEventBus bus = new ToolCallEventBus();
        Sinks.Many<String> model = Sinks.many().unicast().onBackpressureBuffer();
        AtomicReference<String> requestIdSeen = new AtomicReference<>();
        List<String> out = new CopyOnWriteArrayList<>();

        bus.streamWithToolEvents(requestId -> {
            requestIdSeen.set(requestId);
            return model.asFlux();
        }, e -> "erro").subscribe(out::add);

        // Texto longo antes da ferramenta: é resposta, não anúncio, e fica (o anúncio curto sai; ver
        // ToolCallEventBusAnnouncementTest).
        String before = "a".repeat(ToolCallEventBus.ANNOUNCEMENT_LIMIT);
        model.tryEmitNext(before);
        bus.emit(requestIdSeen.get(), EVENT);
        model.tryEmitNext("Fazenda criada.");
        model.tryEmitComplete();

        assertThat(out).containsExactly(before, EVENT, BREAK + "Fazenda criada.");
    }
}
