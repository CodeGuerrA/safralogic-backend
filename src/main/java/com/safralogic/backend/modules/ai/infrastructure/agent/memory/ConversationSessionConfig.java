package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.time.Clock;
import java.time.Duration;

import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * A memória das conversas do assistente: um log de eventos por usuário, na memória de cada instância (se perde ao
 * reiniciar, como antes). A conversa parada some depois de {@link #IDLE} sem uso, o mesmo prazo do fluxo em
 * andamento ({@code FlowStateService}); a varredura é do {@link ConversationSessionSweeper}. O tamanho tem teto
 * ({@link BoundedSessionRepository}), como o Caffeine de antes, e a vida de uma conversa também.
 */
@Configuration
public class ConversationSessionConfig {

    static final Duration IDLE = Duration.ofMinutes(30);

    /** Vida máxima de uma conversa, mesmo sem nunca ficar ociosa: sem ela, uso contínuo mantém o log para sempre. */
    static final Duration MAX_LIFE = Duration.ofHours(8);

    /** O teto de conversas que o Caffeine de antes tinha: a memória do servidor não cresce com o número de usuários. */
    static final int MAX_SESSIONS = 5_000;

    /**
     * Teto de eventos por conversa: 10 vezes a janela de 20 mensagens que volta ao prompt. O log só recebe eventos
     * (nada se apaga nem se trunca), então o único jeito de limitá-lo é recomeçar a conversa.
     */
    static final int MAX_EVENTS_PER_SESSION = 200;

    @Bean
    public SessionRepository conversationSessionRepository(Clock clock) {
        SessionRepository lifetime = new IdleExpirationSessionRepository(InMemorySessionRepository.builder().build(),
                IDLE, MAX_LIFE, clock);
        SessionRepository bounded = new BoundedSessionRepository(lifetime, MAX_SESSIONS, MAX_EVENTS_PER_SESSION,
                IDLE, clock);
        return new ToolExchangeSkippingSessionRepository(bounded);
    }

    @Bean
    public SessionService conversationSessionService(SessionRepository conversationSessionRepository) {
        return DefaultSessionService.builder()
                .sessionRepository(conversationSessionRepository)
                .defaultTimeToLive(IDLE)
                .build();
    }
}
