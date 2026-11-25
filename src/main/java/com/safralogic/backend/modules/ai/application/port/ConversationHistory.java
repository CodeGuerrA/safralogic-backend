package com.safralogic.backend.modules.ai.application.port;

import java.util.List;

/**
 * A leitura do fim de uma conversa, para quem precisa do que foi dito (o retrato da tarefa em espera). Porta à
 * parte de {@link ConversationMemoryPort}, que só esquece: quem recusa por escopo não deve depender de leitura.
 */
public interface ConversationHistory {

    /**
     * As últimas {@code limit} falas da pessoa e do assistente na conversa, da mais antiga para a mais recente: o
     * que o modelo leria no turno seguinte, sem as trocas de ferramenta. Conversa que não existe devolve lista vazia.
     */
    List<ConversationLine> recentMessages(String conversationId, int limit);
}
