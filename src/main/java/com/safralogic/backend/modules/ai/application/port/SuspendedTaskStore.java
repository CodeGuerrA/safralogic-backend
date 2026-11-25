package com.safralogic.backend.modules.ai.application.port;

import java.util.Optional;

import com.safralogic.backend.modules.ai.application.task.SuspendedTask;

/** Onde a tarefa em espera aguarda a retomada. Cada pessoa tem no máximo uma. */
public interface SuspendedTaskStore {

    /** Guarda a tarefa e descarta a anterior da mesma pessoa. */
    void put(String userId, SuspendedTask task);

    /** Olha sem retirar. */
    Optional<SuspendedTask> find(String userId);

    /** Retira a tarefa; quem chama duas vezes a recebe uma vez só. */
    Optional<SuspendedTask> take(String userId);

    /** Não faz nada quando a pessoa não tem tarefa em espera. */
    void discard(String userId);
}
