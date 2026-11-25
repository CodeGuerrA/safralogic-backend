package com.safralogic.backend.modules.ai.application.service;

import java.time.Duration;

/**
 * Por quanto tempo o chat guarda o estado de uma conversa parada: o fluxo em andamento, a memória das trocas e a
 * tarefa em espera somem juntos. Uma fonte só, para os três não se separarem sem ninguém decidir.
 */
public final class ChatRetention {

    /** O estado da conversa some depois de 30 minutos. */
    public static final Duration IDLE = Duration.ofMinutes(30);

    /** O teto de pessoas com estado guardado ao mesmo tempo: a memória das conversas e a tarefa em espera usam o mesmo. */
    public static final long MAX_CONVERSATIONS = 5_000;

    private ChatRetention() {
    }
}
