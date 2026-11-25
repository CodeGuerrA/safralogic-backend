package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * O evento "choices" que o chat desenha: o título no botão, o detalhe opcional embaixo e o número que o próprio
 * chat põe. O campo "detail" só vai quando existe, para o chat não ler nulo.
 */
class ToolCallEventBusChoicesTest {

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };

    @Test
    void emitChoices_withDetail_sendsItNextToTheLabelAndTheValue() {
        bus.emitChoices("req-1", List.of(new Choice("laudo.pdf", "Calcular a calagem", "Lido em 27/08/2026, 10h09")));

        assertThat(events).containsExactly("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"laudo.pdf\",\"value\":\"Calcular a calagem\",\"detail\":\"Lido em 27/08/2026, 10h09\"}]}");
    }

    @Test
    void emitChoices_withoutDetail_leavesTheFieldOutInsteadOfSendingNull() {
        bus.emitChoices("req-1", List.of(new Choice("Talhão 1", "Calcular a calagem do \"Talhão 1\"")));

        assertThat(events).containsExactly("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Talhão 1\",\"value\":\"Calcular a calagem do \\\"Talhão 1\\\"\"}]}");
    }
}
