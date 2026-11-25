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
 * andamento ({@code FlowStateService}); a varredura é do {@link ConversationSessionSweeper}.
 */
@Configuration
public class ConversationSessionConfig {

    static final Duration IDLE = Duration.ofMinutes(30);

    @Bean
    public SessionRepository conversationSessionRepository() {
        return new IdleExpirationSessionRepository(InMemorySessionRepository.builder().build(), IDLE,
                Clock.systemUTC());
    }

    @Bean
    public SessionService conversationSessionService(SessionRepository conversationSessionRepository) {
        return DefaultSessionService.builder()
                .sessionRepository(conversationSessionRepository)
                .defaultTimeToLive(IDLE)
                .build();
    }
}
