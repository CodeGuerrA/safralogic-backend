package com.safralogic.backend.modules.ai.application.port;

/** A memória da conversa do assistente, só no que a aplicação precisa mexer nela. */
public interface ConversationMemoryPort {

    /**
     * Esquece a última resposta que contém {@code marker} e a pergunta que a provocou. Sem essa resposta guardada,
     * não muda nada.
     */
    void forgetLastExchangeAnsweredWith(String conversationId, String marker);
}
