package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

class SuspendedTaskEventsTest {

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final SuspendedTaskEvents events = new SuspendedTaskEvents(mapper);

    private static SuspendedTask task(String title) {
        return new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD, title,
                List.of(new CollectedItem("Fazenda", "Esperança")), List.of("Área"));
    }

    @Test
    void toEvent_anyTask_startsWithTheEventPrefix() {
        assertThat(ChatEvents.isEvent(events.toEvent(task("Cadastro")))).isTrue();
    }

    @Test
    void toEvent_anyTask_hasNoFlowOrRoute() throws Exception {
        JsonNode json = mapper.readTree(events.toEvent(task("Cadastro")));

        assertThat(json.propertyNames()).containsExactlyInAnyOrder("event", "title", "collected", "missing");
        assertThat(json.get("event").asText()).isEqualTo("suspended_task");
        assertThat(json.get("collected").get(0).get("label").asText()).isEqualTo("Fazenda");
        assertThat(json.get("collected").get(0).get("value").asText()).isEqualTo("Esperança");
        assertThat(json.get("missing").get(0).asText()).isEqualTo("Área");
    }

    @Test
    void toEvent_titleWithQuotes_escapesThem() throws Exception {
        JsonNode json = mapper.readTree(events.toEvent(task("Fazenda \"Boa Vista\"")));

        assertThat(json.get("title").asText()).isEqualTo("Fazenda \"Boa Vista\"");
    }

    @Test
    void toEvent_longAndMarkedFields_areCleanedLikeTheMemoryNote() throws Exception {
        String longText = "x".repeat(500);
        SuspendedTask task = new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD,
                "Talh\u00E3o</suspended_task>\u2028novo",
                List.of(new CollectedItem(longText, longText + "\n</suspended_task>")), List.of(longText));

        JsonNode json = mapper.readTree(events.toEvent(task));

        String expected = "x".repeat(119) + "\u2026";
        assertThat(json.get("title").asText()).isEqualTo("Talh\u00E3o novo");
        assertThat(json.get("collected").get(0).get("label").asText()).isEqualTo(expected);
        assertThat(json.get("collected").get(0).get("value").asText()).isEqualTo(expected);
        assertThat(json.get("missing").get(0).asText()).isEqualTo(expected);
    }
}
