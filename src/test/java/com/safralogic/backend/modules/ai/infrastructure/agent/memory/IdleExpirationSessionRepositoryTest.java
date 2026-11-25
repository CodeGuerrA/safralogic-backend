package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;

/** O prazo conta do último uso (como o expireAfterAccess de antes), e a varredura apaga só o que venceu. */
class IdleExpirationSessionRepositoryTest {

    private static final Instant START = Instant.now();

    private Instant now = START;
    private final Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };
    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(new IdleExpirationSessionRepository(InMemorySessionRepository.builder().build(),
                    ConversationSessionConfig.IDLE, ConversationSessionConfig.MAX_LIFE, clock))
            .defaultTimeToLive(ConversationSessionConfig.IDLE)
            .build();
    private final ConversationSessionSweeper sweeper = new ConversationSessionSweeper(sessions, clock);

    private void useAt(Duration afterStart) {
        useAt("u1", afterStart);
    }

    private void useAt(String id, Duration afterStart) {
        now = START.plus(afterStart);
        sessions.findOrCreate(CreateSessionRequest.builder().id(id).build());
        sessions.appendMessage(id, new UserMessage("oi"));
    }

    @Test
    void appendEvent_conversationUsedAgain_empurraVencimentoParaTrintaMinutosDepoisDoUso() {
        useAt(Duration.ZERO);
        useAt(Duration.ofMinutes(20));

        assertThat(sessions.findById("u1").expiresAt()).isEqualTo(START.plus(Duration.ofMinutes(50)));
    }

    @Test
    void sweep_conversaParadaEConversaUsada_apagaSoAParada() {
        useAt("idle", Duration.ZERO);
        useAt(Duration.ZERO);
        useAt(Duration.ofMinutes(20));
        now = START.plus(Duration.ofMinutes(40));

        sweeper.sweep();

        assertThat(sessions.findById("idle")).isNull();
        assertThat(sessions.findById("u1")).isNotNull();
    }

    @Test
    void appendEvent_conversationNeverIdle_limitaVencimentoNaVidaMaxima() {
        useAt(Duration.ZERO);
        for (int minutes = 20; minutes <= 8 * 60; minutes += 20) {
            useAt(Duration.ofMinutes(minutes));
        }
        useAt(Duration.ofMinutes(8 * 60 + 10));

        assertThat(sessions.findById("u1").expiresAt()).isEqualTo(sessions.findById("u1").createdAt().plus(ConversationSessionConfig.MAX_LIFE));
    }
}
