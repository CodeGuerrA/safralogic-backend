package com.safralogic.backend.modules.ai.application.port;

import com.safralogic.backend.modules.ai.application.task.SuspendedTask;

/** Como a tarefa em espera chega ao chat: o evento que o front mostra como cartão de retomada. */
public interface SuspendedTaskNotice {

    String toEvent(SuspendedTask task);
}
