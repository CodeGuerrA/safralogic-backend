package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;

/** O texto que o botão envia ao chat e o que a ferramenta diz quando não há nada a oferecer. */
class ChoicesTest {

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };

    private String offer(String typed, List<String> matches, java.util.function.Function<String, String> request) {
        return ToolCalls.track(bus, "req-1", AssistantTool.CREATE_FARM,
                call -> Choices.offer(bus, "req-1", call, "talhão", typed, matches, List::of, labels -> labels,
                        request));
    }

    @Test
    void offer_blankNameAndNoOptions_saysThereIsNoneRegisteredAndEmitsNoButtons() {
        String reply = offer("  ", List.of(), label -> label);

        assertThat(reply).isEqualTo("Não encontrei nenhum talhão cadastrado.");
        assertThat(events).noneMatch(event -> event.contains("\"choices\""));
        assertThat(events).anyMatch(event -> event.contains("tool_error"));
    }

    @Test
    void offer_typedNameAndNoOptions_namesWhatWasTyped() {
        assertThat(offer("Pivô", List.of(), label -> label)).contains("'Pivô'").contains("Nada foi gravado");
    }

    @Test
    void offer_requestWithSpacesAndLineBreaks_isSentOnOneLine() {
        offer("x", List.of("Talhão 1"), label -> "Listar  as\nvisitas\t " + label + "  ");

        assertThat(events).anyMatch(event -> event.contains("\"value\":\"Listar as visitas Talhão 1\""));
    }

    @Test
    void offer_veryLongRequest_isCappedAtTheLimit() {
        offer("x", List.of("Talhão 1"), label -> "a".repeat(2000));

        assertThat(events).anyMatch(event -> event.contains("\"value\":\"" + "a".repeat(Choices.MAX_REQUEST_LENGTH)
                + "\"}"));
    }

    @Test
    void ref_nameStartingWithTheNoun_doesNotRepeatIt() {
        assertThat(Choices.ref("na fazenda", "Fazenda Boa Vista")).isEqualTo("na \"Fazenda Boa Vista\"");
        assertThat(Choices.ref("na fazenda", "Esperança, produtor Ana Lima"))
                .isEqualTo("na fazenda \"Esperança, produtor Ana Lima\"");
    }

    @Test
    void quote_quotesInsideTheText_doNotBreakTheDelimiter() {
        assertThat(Choices.quote("Visita \"urgente\" ")).isEqualTo("\"Visita 'urgente'\"");
    }

    @Test
    void editRequest_labelWithComma_isDelimitedByQuotes() {
        assertThat(Choices.editRequest("a fazenda", "Esperança, produtor Ana Lima, cidade Sinop",
                List.of("cidade Lucas")))
                .isEqualTo("Editar a fazenda \"Esperança, produtor Ana Lima, cidade Sinop\": cidade Lucas");
    }

    @Test
    void ref_nameStartingWithTheNounWithoutAccent_doesNotRepeatTheNoun() {
        assertThat(Choices.ref("do talhão", "Talhao Guerra")).isEqualTo("do \"Talhao Guerra\"");
    }
}
