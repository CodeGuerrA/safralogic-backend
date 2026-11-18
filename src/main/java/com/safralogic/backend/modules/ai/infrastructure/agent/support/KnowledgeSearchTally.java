package com.safralogic.backend.modules.ai.infrastructure.agent.support;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.ai.chat.model.ToolContext;

/**
 * O que as buscas na base RespondeAgro deram dentro de uma consulta do subagente de manejo. Vai no ToolContext (que
 * não chega ao modelo) para o servidor saber, sem depender do modelo, se algum dado oficial foi de fato lido: quando a
 * Embrapa falha, o modelo recebe o texto do erro e mesmo assim tende a responder de memória.
 */
public final class KnowledgeSearchTally {

    /** Chave do registro no ToolContext da consulta. */
    public static final String CONTEXT_KEY = "knowledgeSearchTally";

    private final AtomicBoolean found = new AtomicBoolean();
    private final AtomicBoolean failed = new AtomicBoolean();

    /** Uma busca devolveu ao menos um resultado da base. */
    public void recordFound() {
        found.set(true);
    }

    /** Uma busca não chegou à base (erro na chamada à Embrapa). */
    public void recordFailed() {
        failed.set(true);
    }

    public boolean anyFound() {
        return found.get();
    }

    public boolean anyFailed() {
        return failed.get();
    }

    /** O registro da consulta em andamento, se quem chamou a ferramenta o pôs no contexto. */
    public static Optional<KnowledgeSearchTally> from(ToolContext toolContext) {
        if (toolContext == null) {
            return Optional.empty();
        }
        return toolContext.getContext().get(CONTEXT_KEY) instanceof KnowledgeSearchTally tally
                ? Optional.of(tally)
                : Optional.empty();
    }
}
