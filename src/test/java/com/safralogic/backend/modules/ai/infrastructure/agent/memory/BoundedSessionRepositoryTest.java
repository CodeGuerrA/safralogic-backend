package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.service.ChatRetention;

/** Os tetos de memória: conversas (a menos usada sai), eventos por conversa (recomeça) e criação concorrente. */
class BoundedSessionRepositoryTest {

    private static final int MAX_SESSIONS = 3;
    private static final int MAX_EVENTS = 4;

    private final SessionService sessions = serviceWith(MAX_SESSIONS, MAX_EVENTS);

    private static SessionService serviceWith(int maxSessions, int maxEvents) {
        return DefaultSessionService.builder()
                .sessionRepository(new BoundedSessionRepository(InMemorySessionRepository.builder().build(),
                        maxSessions, maxEvents, ChatRetention.IDLE, Clock.systemUTC()))
                .build();
    }

    private void use(String id, String text) {
        sessions.findOrCreate(CreateSessionRequest.builder().id(id).build());
        sessions.appendMessage(id, new UserMessage(text));
    }

    @Test
    void saveIfAbsent_sessionOverTheCeiling_apagaAMenosUsadaESemRecusarANova() {
        use("a", "1");
        use("b", "1");
        use("c", "1");
        use("a", "2"); // a passa a ser a mais recente; b é a menos usada

        use("d", "1");

        assertThat(sessions.findById("b")).isNull();
        assertThat(sessions.findById("a")).isNotNull();
        assertThat(sessions.findById("c")).isNotNull();
        assertThat(sessions.findById("d")).isNotNull();
    }

    @Test
    void deleteExpiredSessions_expiredSession_naoContaNoTeto() {
        use("a", "1");
        use("b", "1");
        sessions.create(CreateSessionRequest.builder().id("old").timeToLive(Duration.ofMillis(-1)).build());
        sessions.deleteExpiredSessions(java.time.Instant.now());

        use("c", "1");

        assertThat(List.of("a", "b", "c")).allSatisfy(id -> assertThat(sessions.findById(id)).isNotNull());
    }

    @Test
    void appendEvent_eventCeilingReached_mantemOsRecentesComecandoNumTurnoCompleto() {
        for (int i = 1; i <= MAX_EVENTS / 2; i++) {
            use("a", "m" + i);
            sessions.appendMessage("a", new AssistantMessage("r" + i));
        }

        use("a", "novo");

        assertThat(sessions.getMessages("a")).extracting(Message::getText)
                .containsExactly("m2", "r2", "novo");
        assertThat(sessions.getMessages("a").get(0).getMessageType()).isEqualTo(MessageType.USER);
    }

    @Test
    void appendEvent_eventCeilingReachedMidTurn_naoDeixaOTurnoEmAndamentoSemAPergunta() {
        use("a", "m1");
        sessions.appendMessage("a", new AssistantMessage("r1"));
        use("a", "m2");
        sessions.appendMessage("a", new AssistantMessage("r2"));

        sessions.appendMessage("a", new AssistantMessage("resposta do turno em andamento"));

        assertThat(sessions.getMessages("a")).extracting(Message::getText)
                .containsExactly("m2", "r2", "resposta do turno em andamento");
    }

    @Test
    void appendEvent_eventCeilingReached_preservaCriacaoEMetadadosDaConversa() {
        Instant created = sessions.findOrCreate(CreateSessionRequest.builder().id("a").metadata(Map.of("dono", "u1"))
                .build()).createdAt();
        for (int i = 1; i <= MAX_EVENTS; i++) {
            sessions.appendMessage("a", new UserMessage("m" + i));
        }

        sessions.appendMessage("a", new UserMessage("novo"));

        assertThat(sessions.findById("a").createdAt()).isEqualTo(created);
        assertThat(sessions.findById("a").metadata()).containsEntry("dono", "u1");
    }

    @Test
    void appendEvent_belowTheEventCeiling_naoPerdeNada() {
        for (int i = 1; i < MAX_EVENTS; i++) {
            use("a", "m" + i);
        }

        assertThat(sessions.getMessages("a")).hasSize(MAX_EVENTS - 1);
    }

    @Test
    void saveIfAbsent_concurrentCreation_nuncaPassaDoTeto() throws Exception {
        SessionService concurrent = serviceWith(50, 200);
        int users = 400;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<java.util.concurrent.Future<?>> tasks = IntStream.range(0, users)
                    .mapToObj(i -> pool.submit(() -> {
                        start.await();
                        concurrent.findOrCreate(CreateSessionRequest.builder().id("u" + i).build());
                        concurrent.appendMessage("u" + i, new UserMessage("oi"));
                        return null;
                    }))
                    .collect(java.util.stream.Collectors.<java.util.concurrent.Future<?>>toList());
            start.countDown();
            for (var task : tasks) {
                task.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        long alive = IntStream.range(0, users).filter(i -> concurrent.findById("u" + i) != null).count();
        assertThat(alive).isEqualTo(50);
    }
}
