package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.SuspendedTaskNotice;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** O evento {@code suspended_task}: só o que a pessoa vê (título, o que já foi dito e o que falta). */
@Component
@RequiredArgsConstructor
public class SuspendedTaskEvents implements SuspendedTaskNotice {

    private final ObjectMapper objectMapper;

    @Override
    public String toEvent(SuspendedTask task) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("event", "suspended_task");
        event.put("title", task.title());
        event.put("collected", task.collected());
        event.put("missing", task.missing());
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JacksonException e) {
            throw new IllegalStateException("Não foi possível montar o evento da tarefa em espera", e);
        }
    }
}
