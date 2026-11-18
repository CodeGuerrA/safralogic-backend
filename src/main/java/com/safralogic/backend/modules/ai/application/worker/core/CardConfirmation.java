package com.safralogic.backend.modules.ai.application.worker.core;

/**
 * Confirmação pelo cartão: as ferramentas que cadastram, editam ou agendam só preparam a mudança, e a pessoa confirma
 * no cartão que o chat mostra logo depois da resposta. A regra vive aqui uma vez e entra no prompt de cada especialista
 * que prepara mudanças; o exemplo de frase e os verbos proibidos continuam em cada prompt, porque mudam com a entidade.
 */
public final class CardConfirmation {

    /** A regra que cada especialista que prepara mudanças põe no prompt. */
    public static final String RULE = "The tools that create, edit or schedule only PREPARE the change: nothing is saved "
            + "until the user clicks Confirmar on the card the chat shows right after your reply. "
            + "After such a tool call, respond with EXACTLY one short pt-BR line saying the change is ready to be reviewed "
            + "and confirmed on the card, and do not say where the card is (never \"acima\" or \"abaixo\"). "
            + "Do NOT ask for confirmation in the text and do NOT repeat the data: the card already lists it. "
            + "If the tool shows options as buttons (the name matched none or several records), ask in one short line "
            + "that the user pick one.";

    /** Onde a regra entra no texto do prompt. */
    public static final String PLACEHOLDER = "{cardConfirmationRule}";

    private CardConfirmation() {
    }

    /** O prompt com a regra no lugar do marcador. */
    public static String withRule(String prompt) {
        return prompt.replace(PLACEHOLDER, RULE);
    }
}
