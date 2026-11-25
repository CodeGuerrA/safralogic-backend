package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionRepository;

/**
 * Dá teto ao tamanho da memória das conversas, que o repositório em memória do Spring AI não tem.
 *
 * <p>
 * <b>Esta classe substitui de propósito o invariante do repositório de sessão.</b> A documentação da session memory
 * diz que o log só recebe eventos ("Existing events never move, change or disappear"). Aqui, ao passar de
 * {@code maxEvents}, a conversa é apagada e recomeçada: eventos somem. A troca é uma decisão do módulo (README do
 * módulo {@code ai}, decisão 6): sem teto, o log de um usuário que não para de conversar cresceria sem limite no
 * servidor.
 *
 * <ul>
 * <li><b>Conversas:</b> ao criar a que passa de {@code maxSessions}, sai a menos usada recentemente (a de gravação
 * mais antiga). Nunca recusa a criação: ninguém fica sem chat.
 * <li><b>Eventos por conversa:</b> ao chegar em {@code maxEvents}, a conversa recomeça vazia (mesmo id, mesmos
 * metadados) e o evento novo é o primeiro do log novo.
 * </ul>
 *
 * <p>
 * As gravações andam sob uma trava só: são operações em memória, e a ordem "ver o tamanho, recomeçar, gravar" não
 * pode ser cortada por outra gravação da mesma conversa. A leitura não toma a trava.
 */
final class BoundedSessionRepository implements SessionRepository {

    private final SessionRepository delegate;
    private final int maxSessions;
    private final int maxEvents;
    private final Duration idle;
    private final Clock clock;

    /** Conversas em ordem de uso, a menos recente primeiro. Só mexe sob a trava (this). */
    private final Map<String, Boolean> recentlyUsed = new LinkedHashMap<>();

    BoundedSessionRepository(SessionRepository delegate, int maxSessions, int maxEvents, Duration idle, Clock clock) {
        this.delegate = delegate;
        this.maxSessions = maxSessions;
        this.maxEvents = maxEvents;
        this.idle = idle;
        this.clock = clock;
    }

    @Override
    public synchronized boolean saveIfAbsent(Session session) {
        boolean created = delegate.saveIfAbsent(session);
        if (created) {
            markUsed(session.id());
            evictLeastRecentlyUsed();
        }
        return created;
    }

    @Override
    public synchronized void appendEvent(SessionEvent event) {
        prepareForAppend(event.getSessionId());
        delegate.appendEvent(event);
        markUsed(event.getSessionId());
    }

    /** A compactação grava eventos que apontam para os antigos: recomeçar aqui os deixaria sem referência. */
    @Override
    public synchronized boolean appendEvents(String sessionId, List<SessionEvent> events, long expectedVersion) {
        boolean appended = delegate.appendEvents(sessionId, events, expectedVersion);
        if (appended) {
            markUsed(sessionId);
        }
        return appended;
    }

    @Override
    public synchronized void delete(String sessionId) {
        delegate.delete(sessionId);
        recentlyUsed.remove(sessionId);
    }

    @Override
    public synchronized int deleteExpiredSessions(Instant before) {
        int deleted = delegate.deleteExpiredSessions(before);
        if (deleted > 0) {
            recentlyUsed.keySet().removeIf(id -> delegate.findById(id) == null);
        }
        return deleted;
    }

    /**
     * Recomeça a conversa cheia. Se a conversa saiu entre a criação e a gravação (a menos usada, com o teto cheio),
     * ela volta vazia: o pedido em andamento não pode falhar por causa do teto.
     */
    private void prepareForAppend(String sessionId) {
        Session session = delegate.findById(sessionId);
        if (session != null && delegate.findEvents(sessionId, EventFilter.all()).size() < maxEvents) {
            return;
        }
        delegate.delete(sessionId);
        Instant now = Instant.now(clock);
        delegate.saveIfAbsent(Session.builder()
                .id(sessionId)
                .createdAt(now)
                .expiresAt(now.plus(idle))
                .metadata(session == null ? Map.of() : session.metadata())
                .build());
        markUsed(sessionId);
        evictLeastRecentlyUsed();
    }

    private void markUsed(String sessionId) {
        recentlyUsed.remove(sessionId);
        recentlyUsed.put(sessionId, Boolean.TRUE);
    }

    private void evictLeastRecentlyUsed() {
        Iterator<String> oldest = recentlyUsed.keySet().iterator();
        while (recentlyUsed.size() > maxSessions && oldest.hasNext()) {
            delegate.delete(oldest.next());
            oldest.remove();
        }
    }

    @Override
    public Session save(Session session) {
        return delegate.save(session);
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
    public long getEventVersion(String sessionId) {
        return delegate.getEventVersion(sessionId);
    }

    @Override
    public List<SessionEvent> findEvents(String sessionId, EventFilter filter) {
        return delegate.findEvents(sessionId, filter);
    }
}
