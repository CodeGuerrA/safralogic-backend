package com.safralogic.backend.modules.ai.application.port;

/**
 * Anotações que a aplicação grava na memória da conversa de um especialista, no papel do assistente. Serve ao
 * retrato da tarefa retomada e à decisão tomada num cartão ({@code CardDecisionNote}): eles precisam sobreviver aos turnos seguintes e aos novos retratos, que leem a mesma
 * memória ({@link ConversationHistory}), e um contexto passado só numa chamada some na chamada seguinte.
 */
public interface ConversationNotes {

    /** Grava {@code text} como mensagem do assistente no fim da conversa {@code conversationId}. */
    void addAssistantNote(String conversationId, String text);
}
