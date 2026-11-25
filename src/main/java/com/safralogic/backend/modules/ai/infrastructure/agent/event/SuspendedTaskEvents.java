package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.SuspendedTaskNotice;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.task.TaskText;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** O evento {@code suspended_task}: só o que a pessoa vê (título, o que já foi dito e o que falta), com a mesma limpeza da nota do especialista. */
@Component
@RequiredArgsConstructor
public class SuspendedTaskEvents implements SuspendedTaskNotice {

    private final ObjectMapper objectMapper;

    @Override
    public String toEvent(SuspendedTask task) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("event", "suspended_task");
        event.put("title", TaskText.line(task.title()));
        event.put("collected", task.collected().stream()
                .map(item -> new CollectedItem(TaskText.line(item.label()), TaskText.line(item.value()))).toList());
        event.put("missing", task.missing().stream().map(TaskText::line).toList());
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JacksonException e) {
            throw new IllegalStateException("Não foi possível montar o evento da tarefa em espera", e);
        }
    }
}
