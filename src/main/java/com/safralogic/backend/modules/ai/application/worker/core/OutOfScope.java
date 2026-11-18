package com.safralogic.backend.modules.ai.application.worker.core;

/**
 * Recusa de escopo dos agentes de ferramentas. Em vez de uma frase pronta (que o modelo reescrevia e que deixava a
 * pessoa sem resposta), o agente devolve só a marca; o servidor a reconhece, nunca a mostra e repassa o pedido ao
 * especialista certo.
 */
public final class OutOfScope {

    public static final String MARKER = "[[FORA_DO_ESCOPO]]";

    /** A regra que cada agente de escopo fechado põe no prompt, no lugar da antiga frase de recusa. */
    public static final String RULE = "If the request is outside your scope, or asks for an action you have no tool for, "
            + "reply with exactly " + MARKER + " and nothing else: no apology, no explanation, no other text. "
            + "The server hands the request to the right specialist.";

    /** Onde a regra entra no texto do prompt. */
    public static final String PLACEHOLDER = "{outOfScopeRule}";

    private OutOfScope() {
    }

    /** O prompt com a regra no lugar do marcador. */
    public static String withRule(String prompt) {
        return prompt.replace(PLACEHOLDER, RULE);
    }
}
