package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.time.Clock;
import java.time.Duration;

import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.application.service.ChatRetention;

/**
 * A memória das conversas do assistente: um log de eventos por usuário, na memória de cada instância (se perde ao
 * reiniciar, como antes). A conversa parada some depois de {@link ChatRetention#IDLE} sem uso, o mesmo prazo do
 * fluxo em andamento ({@code FlowStateService}); a varredura é do {@link ConversationSessionSweeper}. O número de
 * conversas tem o teto de {@link ChatRetention#MAX_CONVERSATIONS}, o mesmo da tarefa em espera, aplicado pelo
 * {@link BoundedSessionRepository}; a vida de uma conversa também tem limite.
 */
@Configuration
public class ConversationSessionConfig {

    /** Vida máxima de uma conversa, mesmo sem nunca ficar ociosa: sem ela, uso contínuo mantém o log para sempre. */
    static final Duration MAX_LIFE = Duration.ofHours(8);

    /**
     * Teto de eventos por conversa: 10 vezes a janela de 20 mensagens que volta ao prompt. Ao chegar nele, saem os
     * eventos mais antigos, sempre num começo de turno ({@link BoundedSessionRepository}).
     */
    static final int MAX_EVENTS_PER_SESSION = 200;

    @Bean
    public SessionRepository conversationSessionRepository(Clock clock) {
        SessionRepository lifetime = new IdleExpirationSessionRepository(InMemorySessionRepository.builder().build(),
                ChatRetention.IDLE, MAX_LIFE, clock);
        SessionRepository bounded = new BoundedSessionRepository(lifetime,
                Math.toIntExact(ChatRetention.MAX_CONVERSATIONS), MAX_EVENTS_PER_SESSION, ChatRetention.IDLE, clock);
        return new ToolExchangeSkippingSessionRepository(bounded);
    }

    @Bean
    public SessionService conversationSessionService(SessionRepository conversationSessionRepository) {
        return DefaultSessionService.builder()
                .sessionRepository(conversationSessionRepository)
                .defaultTimeToLive(ChatRetention.IDLE)
                .build();
    }
}
