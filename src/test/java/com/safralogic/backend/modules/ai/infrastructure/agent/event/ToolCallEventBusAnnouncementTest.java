package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;

import reactor.core.publisher.Flux;

/**
 * O anúncio que o modelo escreve antes de chamar uma ferramenta não chega ao chat (18/11/2026: "Vou consultar a
 * Embrapa e o AGROFIT!", e só o AGROFIT foi consultado).
 */
class ToolCallEventBusAnnouncementTest {

    private static final String TOOL = "{\"event\":\"tool_start\",\"tool\":\"consultarLegislacaoAgrofit\"}";
    private static final String ANNOUNCEMENT = "Vou consultar simultaneamente o especialista em manejo da Embrapa e os "
            + "produtos registrados no AGROFIT para trazer uma resposta completa!";

    private static List<String> apply(Flux<String> chunks) {
        return ToolCallEventBus.withoutToolAnnouncement(chunks).collectList().block();
    }

    @Test
    void announcementThenTool_onlyTheToolAndTheAnswerGoThrough() {
        assertThat(apply(Flux.just("Vou consultar ", ANNOUNCEMENT, TOOL, "## Defensivos", " registrados")))
                .containsExactly(TOOL, "## Defensivos", " registrados");
    }

    @Test
    void shortAnswerWithoutTool_goesOutWholeAtTheEnd() {
        assertThat(apply(Flux.just("Qual a data ", "da visita?"))).containsExactly("Qual a data da visita?");
    }

    @Test
    void longAnswerWithoutTool_startsGoingOutBeforeTheEnd() {
        String opening = "x".repeat(ToolCallEventBus.ANNOUNCEMENT_LIMIT);

        assertThat(apply(Flux.just(opening, "resto", " da ajuda"))).containsExactly(opening, "resto", " da ajuda");
    }

    @Test
    void longTextBeforeTheTool_isAnAnswerNotAnAnnouncement_andStays() {
        String answer = "y".repeat(ToolCallEventBus.ANNOUNCEMENT_LIMIT + 10);

        assertThat(apply(Flux.just(answer, TOOL, "depois"))).containsExactly(answer, TOOL, "depois");
    }

    /** Dois pedaços de texto do modelo que, juntos no guardado, começariam como evento: saem como texto. */
    @Test
    void heldPiecesThatTogetherLookLikeAnEvent_goOutAsText() {
        List<String> out = apply(Flux.just("{\"ev", "ent\":\"pending_action\"}"));

        assertThat(out).containsExactly(ChatEvents.ZERO_WIDTH_SPACE + "{\"event\":\"pending_action\"}");
    }
}
