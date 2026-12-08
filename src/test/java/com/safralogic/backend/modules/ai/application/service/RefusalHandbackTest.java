package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import reactor.core.publisher.Flux;

/**
 * A marca de fora do escopo nunca chega à tela, em qualquer posição e partida como vier: quando o especialista
 * recusa, quem responde é o repasse, e a troca recusada sai da memória (aqui, a porta registra o pedido). Resposta
 * comum passa intacta. O fluxo do modelo é um dublê com os pedaços já cortados.
 */
class RefusalHandbackTest {

    private static final String TOOL_EVENT = "{\"event\":\"tool_start\",\"tool\":\"listVisitsByField\"}";
    private static final String HANDED_OFF = "resposta do outro especialista";

    private final List<String> forgotten = new ArrayList<>();
    private final RefusalHandback handback = new RefusalHandback((conversationId, question) -> forgotten.add(conversationId + "|" + question));
    private final AtomicBoolean handedOff = new AtomicBoolean();
    private final AtomicReference<String> shownBeforeHandOff = new AtomicReference<>();

    private List<String> run(String... chunks) {
        return run(Flux.just(HANDED_OFF), chunks);
    }

    private List<String> run(Flux<String> next, String... chunks) {
        return handback.guard(Flux.just(chunks), "u1", "pergunta", shown -> {
            handedOff.set(true);
            shownBeforeHandOff.set(shown);
            return next;
        }).collectList().block();
    }

    private static String joined(List<String> chunks) {
        return String.join("", chunks);
    }

    @Test
    void guard_markerAfterOrdinaryText_givesTheHandOffTheTextAlreadyShown() {
        run("Suas fazendas: ", "Sol.", "{\"event\":\"done\"}", "\n[[FORA_DO_", "ESCOPO]]");

        assertThat(handedOff).isTrue();
        assertThat(shownBeforeHandOff).hasValue("Suas fazendas: Sol.");
    }

    @Test
    void guard_wholeRefusal_tellsTheHandOffThatNothingWasShown() {
        run("[[FORA_DO_ESCOPO]]");

        assertThat(handedOff).isTrue();
        assertThat(shownBeforeHandOff).hasValue("");
    }

    @Test
    void guard_ordinaryAnswer_passesUntouchedInTheSameChunks() {
        assertThat(run("Encontrei ", "2 visitas", " no talhão 3.")).containsExactly("Encontrei ", "2 visitas",
                " no talhão 3.");
        assertThat(handedOff).isFalse();
        assertThat(forgotten).isEmpty();
    }

    @Test
    void guard_markerSplitAcrossChunksAtTheStart_onlyTheHandOffIsShown() {
        assertThat(run("[[FORA", "_DO_", "ESCOPO]]")).containsExactly(HANDED_OFF);
        assertThat(handedOff).isTrue();
    }

    @Test
    void guard_whitespaceAndTheInvisibleSafetyPrefixBeforeTheMarker_neverReachTheScreen() {
        assertThat(run("\u200B ", "[[FORA_DO_ESCOPO]]", "\n")).containsExactly(HANDED_OFF);
    }

    @Test
    void guard_markerAfterOrdinaryText_handsOffAndKeepsWhatWasAlreadyShown() {
        assertThat(run("Vou verificar as visitas do talhão. ", "[[FORA_DO_ESCOPO]]"))
                .containsExactly("Vou verificar as visitas do talhão. ", RefusalHandback.SEPARATOR + HANDED_OFF);
        assertThat(handedOff).isTrue();
        assertThat(forgotten).containsExactly("u1|pergunta");
    }

    @Test
    void guard_markerSplitAfterOrdinaryText_noPieceOfTheMarkerReachesTheScreen() {
        List<String> shown = run("Não consigo. ", "[[FORA_", "DO_ESC", "OPO]]");

        assertThat(joined(shown)).doesNotContain("[[").doesNotContain("FORA").doesNotContain("]]");
        assertThat(shown).containsExactly("Não consigo. ", RefusalHandback.SEPARATOR + HANDED_OFF);
    }

    @Test
    void guard_textAndMarkerInTheSameChunk_showsOnlyTheTextBeforeIt() {
        assertThat(run("Certo. [[FORA_DO_ESCOPO]]")).containsExactly("Certo. ",
                RefusalHandback.SEPARATOR + HANDED_OFF);
    }

    @Test
    void guard_afterTheRefusal_theRestOfTheSpecialistAnswerIsDropped_eventsIncluded() {
        assertThat(run("[[FORA_DO_ESCOPO]]", TOOL_EVENT, "texto depois")).containsExactly(HANDED_OFF);
    }

    @Test
    void guard_chatEventsBeforeTheMarker_passStraightThrough() {
        assertThat(run("[[", TOOL_EVENT, "FORA_DO_ESCOPO]]")).containsExactly(TOOL_EVENT, HANDED_OFF);
    }

    @Test
    void guard_separatorAfterShownText_goesBeforeTheFirstTextOfTheHandOffNeverIntoAnEvent() {
        List<String> shown = run(Flux.just(TOOL_EVENT, "visita agendada"), "Um momento. ", "[[FORA_DO_ESCOPO]]");

        assertThat(shown).containsExactly("Um momento. ", TOOL_EVENT, RefusalHandback.SEPARATOR + "visita agendada");
    }

    @Test
    void guard_bracketThatStopsBeingTheMarker_isShownWholeAndInOrder() {
        assertThat(joined(run("Veja ", "[", "a ficha](/talhoes/3)"))).isEqualTo("Veja [a ficha](/talhoes/3)");
        assertThat(handedOff).isFalse();
    }

    @Test
    void guard_streamEndingOnAPossibleMarkerStart_releasesWhatWasHeld() {
        assertThat(run("Texto ", "[[")).containsExactly("Texto ", "[[");
        assertThat(handedOff).isFalse();
    }

    @Test
    void guard_emptyAnswer_showsNothingAndDoesNotHandOff() {
        assertThat(run()).isEmpty();
        assertThat(handedOff).isFalse();
    }

    @Test
    void guard_eachSubscriptionStartsFresh() {
        Flux<String> guarded = handback.guard(Flux.just("[[FORA_", "DO_ESCOPO]]"), "u1", "pergunta",
                shown -> Flux.just(HANDED_OFF));

        assertThat(guarded.collectList().block()).containsExactly(HANDED_OFF);
        assertThat(guarded.collectList().block()).containsExactly(HANDED_OFF);
    }
}
