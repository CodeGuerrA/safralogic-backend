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
 * diz que o log só recebe eventos ("Existing events never move, change or disappear"). Aqui, ao chegar em
 * {@code maxEvents}, os eventos mais antigos saem: eventos somem. A troca é uma decisão do módulo (README do módulo
 * {@code ai}, decisão 6): sem teto, o log de um usuário que não para de conversar cresceria sem limite no servidor.
 *
 * <ul>
 * <li><b>Conversas:</b> ao criar a que passa de {@code maxSessions}, sai a menos usada recentemente (a de gravação
 * mais antiga). Nunca recusa a criação: ninguém fica sem chat.
 * <li><b>Eventos por conversa:</b> ao chegar em {@code maxEvents}, ficam só os mais recentes (cerca de metade do
 * teto), cortando sempre num começo de turno do usuário, para nenhum turno ficar sem a pergunta. A conversa mantém
 * o mesmo id, a data de criação e os metadados.
 * </ul>
 *
 * <p>
 * As gravações andam sob uma trava só: são operações em memória, e a ordem "ver o tamanho, aparar, gravar" não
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
     * Apara a conversa cheia, mantendo os eventos mais recentes a partir de um começo de turno. Se a conversa saiu
     * entre a criação e a gravação (a menos usada, com o teto cheio), ela volta vazia: o pedido em andamento não
     * pode falhar por causa do teto.
     */
    private void prepareForAppend(String sessionId) {
        Session session = delegate.findById(sessionId);
        List<SessionEvent> events = session == null ? List.of() : delegate.findEvents(sessionId, EventFilter.all());
        if (session != null && events.size() < maxEvents) {
            return;
        }
        Instant now = Instant.now(clock);
        delegate.delete(sessionId);
        delegate.saveIfAbsent(Session.builder()
                .id(sessionId)
                .createdAt(session == null ? now : session.createdAt())
                .expiresAt(session == null ? now.plus(idle) : session.expiresAt())
                .metadata(session == null ? Map.of() : session.metadata())
                .build());
        List<SessionEvent> kept = events.subList(firstKept(events), events.size());
        if (!kept.isEmpty()) {
            delegate.appendEvents(sessionId, kept, delegate.getEventVersion(sessionId));
        }
        markUsed(sessionId);
        evictLeastRecentlyUsed();
    }

    /** O primeiro evento que fica: o começo de turno mais próximo do que cabe na metade do teto. */
    private int firstKept(List<SessionEvent> events) {
        int from = Math.max(0, events.size() - maxEvents / 2);
        for (int i = from; i < events.size(); i++) {
            if (events.get(i).isTurnStart()) {
                return i;
            }
        }
        for (int i = events.size() - 1; i >= 0; i--) {
            if (events.get(i).isTurnStart()) {
                return i;
            }
        }
        return events.size();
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
