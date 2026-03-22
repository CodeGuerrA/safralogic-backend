package com.safralogic.backend.modules.ai.infrastructure.adapter.factory;

/**
 * Fábrica de workers especialistas.
 * Cria o worker correto baseado no domínio da tarefa,
 * desacoplando o Supervisor dos tipos concretos.
 */
public interface SpecialistWorkerFactory {
    SpecialistWorker createFor(String domain);
}
