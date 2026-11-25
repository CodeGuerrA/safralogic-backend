package com.safralogic.backend.modules.ai.infrastructure.agent.support;

/** Soma ao prompt de sistema do especialista o contexto extra que a aplicação mandou (a tarefa retomada). */
public final class SystemContext {

    private SystemContext() {
    }

    /** O prompt, seguido do contexto numa linha em branco; sem contexto, o prompt como estava. */
    public static String append(String systemPrompt, String systemContext) {
        if (systemContext == null || systemContext.isBlank()) {
            return systemPrompt;
        }
        return systemPrompt + "\n\n" + systemContext;
    }
}
