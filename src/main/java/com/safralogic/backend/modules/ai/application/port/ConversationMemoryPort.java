package com.safralogic.backend.modules.ai.application.port;

/** A memória da conversa do assistente, só no que a aplicação precisa mexer nela. */
public interface ConversationMemoryPort {

    /**
     * Tira da conversa a última pergunta que ficou sem resposta guardada, para ela não voltar ao prompt seguinte.
     * É o que acontece quando o especialista recusa por escopo: a resposta recusada nunca é gravada, só a pergunta.
     * Se a última pergunta já tem resposta, ou a conversa não existe, não muda nada.
     */
    void forgetUnansweredQuestion(String conversationId);
}
