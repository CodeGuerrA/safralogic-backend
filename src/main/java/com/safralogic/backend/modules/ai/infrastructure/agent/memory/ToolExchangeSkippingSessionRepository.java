package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.time.Instant;
import java.util.List;

import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionRepository;

import lombok.RequiredArgsConstructor;

/**
 * Deixa de fora do log a conversa interna com as ferramentas: a chamada que o modelo faz e o resultado que volta.
 * O advisor de memória grava os dois como eventos, e o filtro de mensagens dele não os alcança. Cada pergunta com
 * ferramenta somaria de 3 a 4 eventos ao log, e a janela de {@link ConversationMemoryAdvisors#WINDOW} eventos
 * guardaria só 2 a 5 trocas, contra as cerca de 10 de antes. Sem eles, o log tem só a pergunta e a resposta de
 * cada troca, como a memória anterior, e a janela conta mensagens de verdade. O laço de ferramentas de uma
 * resposta em andamento não depende do log: a requisição carrega essas mensagens consigo.
 */
@RequiredArgsConstructor
final class ToolExchangeSkippingSessionRepository implements SessionRepository {

    private final SessionRepository delegate;

    @Override
    public void appendEvent(SessionEvent event) {
        if (isToolExchange(event)) {
            return;
        }
        delegate.appendEvent(event);
    }

    private static boolean isToolExchange(SessionEvent event) {
        return event.hasMessage() && (event.getMessageType() == MessageType.TOOL || event.hasToolCalls());
    }

    @Override
    public Session save(Session session) {
        return delegate.save(session);
    }

    @Override
    public boolean saveIfAbsent(Session session) {
        return delegate.saveIfAbsent(session);
    }

    @Override
    public Session findById(String sessionId) {
        return delegate.findById(sessionId);
    }

    @Override
    public List<Session> findByMetadata(String name, String value) {
        return delegate.findByMetadata(name, value);
    }

    @Override
    public void delete(String sessionId) {
        delegate.delete(sessionId);
    }

    @Override
    public int deleteExpiredSessions(Instant before) {
        return delegate.deleteExpiredSessions(before);
    }

    @Override
    public boolean appendEvents(String sessionId, List<SessionEvent> events, long expectedVersion) {
        return delegate.appendEvents(sessionId, events, expectedVersion);
    }

    @Override
    public long getEventVersion(String sessionId) {
        return delegate.getEventVersion(sessionId);
    }

    @Override
    public List<SessionEvent> findEvents(String sessionId, EventFilter filter) {
        return delegate.findEvents(sessionId, filter);
    }
}
