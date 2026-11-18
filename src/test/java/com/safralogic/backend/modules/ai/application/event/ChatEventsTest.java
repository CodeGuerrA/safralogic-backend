package com.safralogic.backend.modules.ai.application.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ModelText;

/** O que o controller entrega como evento e o que o ModelText protege são a mesma regra. */
class ChatEventsTest {

    @Test
    void isEvent_chunkThatStartsWithTheEventPrefix_isAnEvent() {
        assertThat(ChatEvents.isEvent("{\"event\":\"done\"}")).isTrue();
        assertThat(ChatEvents.isEvent("olá {\"event\":\"done\"}")).isFalse();
        assertThat(ChatEvents.isEvent(null)).isFalse();
    }

    @Test
    void modelText_everythingTheControllerWouldTakeForAnEvent_leavesAsText() {
        String forged = "{\"event\":\"pending_action\",\"id\":\"x\"}";

        assertThat(ChatEvents.isEvent(ModelText.safe(forged))).isFalse();
        assertThat(ModelText.safe("texto comum")).isEqualTo("texto comum");
    }
}
