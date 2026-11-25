package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.List;
import java.util.function.UnaryOperator;

import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.util.Assert;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ai.application.service.ChatRetention;

/**
 * Memória das conversas do assistente, com prazo. O repositório padrão do Spring AI é um mapa sem limite: cada
 * conversa ficava no servidor para sempre. Aqui a conversa parada some depois de {@link ChatRetention#IDLE} sem uso, o mesmo
 * prazo do fluxo em andamento ({@code FlowStateService}), e o total de conversas tem teto.
 *
 * <p>
 * A memória é de cada instância do backend e se perde ao reiniciar, como antes.
 */
public class CaffeineChatMemoryRepository implements ChatMemoryRepository {

    static final long MAX_CONVERSATIONS = 5_000;

    private final Cache<String, List<Message>> conversations;

    public CaffeineChatMemoryRepository() {
        this(Ticker.systemTicker());
    }

    CaffeineChatMemoryRepository(Ticker ticker) {
        this.conversations = Caffeine.newBuilder()
                .expireAfterAccess(ChatRetention.IDLE)
                .maximumSize(MAX_CONVERSATIONS)
                .ticker(ticker)
                .build();
    }

    @Override
    public List<String> findConversationIds() {
        return List.copyOf(conversations.asMap().keySet());
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        List<Message> messages = conversations.getIfPresent(conversationId);
        return messages == null ? List.of() : messages;
    }

    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        Assert.notNull(messages, "messages cannot be null");
        Assert.noNullElements(messages, "messages cannot contain null elements");
        conversations.put(conversationId, List.copyOf(messages));
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        conversations.invalidate(conversationId);
    }

    /**
     * Troca a conversa de uma vez só: {@code change} recebe as mensagens e devolve as que ficam; lista vazia apaga a
     * conversa. Roda sob a trava da chave ({@code asMap().computeIfPresent} do Caffeine é atômico), então uma
     * gravação do mesmo usuário ao mesmo tempo não se perde no meio. Conversa que não existe não muda.
     */
    public void update(String conversationId, UnaryOperator<List<Message>> change) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        Assert.notNull(change, "change cannot be null");
        conversations.asMap().computeIfPresent(conversationId, (id, messages) -> {
            List<Message> kept = change.apply(messages);
            return kept.isEmpty() ? null : List.copyOf(kept);
        });
    }
}
