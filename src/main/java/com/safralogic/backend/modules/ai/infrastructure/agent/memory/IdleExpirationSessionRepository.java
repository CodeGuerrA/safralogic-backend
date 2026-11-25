package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionRepository;

import lombok.RequiredArgsConstructor;

/**
 * Faz o prazo da sessão contar a partir do último uso, como o {@code expireAfterAccess} do Caffeine de antes. O
 * {@code DefaultSessionService} fixa o vencimento na criação, então uma conversa ativa venceria 30 min depois do
 * primeiro pedido. Aqui cada gravação de evento (todo pedido grava a pergunta) empurra o vencimento para
 * {@code agora + idle}, mas nunca além de {@code criação + maxLife}: sem esse limite, uma sessão que nunca fica
 * ociosa viveria para sempre. Sessão vencida e ainda não varrida conta como inexistente (o repositório em memória
 * não olha o vencimento), como a entrada vencida do Caffeine de antes: nenhuma conversa velha volta a valer.
 */
@RequiredArgsConstructor
final class IdleExpirationSessionRepository implements SessionRepository {

    private final SessionRepository delegate;
    private final Duration idle;
    private final Duration maxLife;
    private final Clock clock;

    @Override
    public void appendEvent(SessionEvent event) {
        delegate.appendEvent(event);
        renew(event.getSessionId());
    }

    @Override
    public boolean appendEvents(String sessionId, List<SessionEvent> events, long expectedVersion) {
        boolean appended = delegate.appendEvents(sessionId, events, expectedVersion);
        if (appended) {
            renew(sessionId);
        }
        return appended;
    }

    /** Só renova sessão que existe: {@code save} de uma sessão varrida a recriaria vazia. */
    private void renew(String sessionId) {
        Session session = findById(sessionId);
        if (session == null) {
            return;
        }
        Instant idleLimit = Instant.now(clock).plus(idle);
        Instant absoluteLimit = session.createdAt().plus(maxLife);
        delegate.save(Session.builder()
                .id(session.id())
                .createdAt(session.createdAt())
                .expiresAt(idleLimit.isBefore(absoluteLimit) ? idleLimit : absoluteLimit)
                .metadata(session.metadata())
                .build());
    }

    @Override
    public Session save(Session session) {
        return delegate.save(session);
    }

    /** Uma conversa vencida e ainda não varrida dá lugar à nova, vazia. */
    @Override
    public boolean saveIfAbsent(Session session) {
        if (isExpired(delegate.findById(session.id()))) {
            delegate.delete(session.id());
        }
        return delegate.saveIfAbsent(session);
    }

    @Override
    public Session findById(String sessionId) {
        Session session = delegate.findById(sessionId);
        return isExpired(session) ? null : session;
    }

    private boolean isExpired(Session session) {
        return session != null && session.expiresAt() != null && session.expiresAt().isBefore(Instant.now(clock));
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
    public long getEventVersion(String sessionId) {
        return delegate.getEventVersion(sessionId);
    }

    @Override
    public List<SessionEvent> findEvents(String sessionId, EventFilter filter) {
        return delegate.findEvents(sessionId, filter);
    }
}
