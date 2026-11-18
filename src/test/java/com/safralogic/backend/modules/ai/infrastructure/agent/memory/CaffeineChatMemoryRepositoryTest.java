package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

/** A conversa parada some sozinha; a que está em uso fica. O relógio é de mentira: nenhuma espera real. */
class CaffeineChatMemoryRepositoryTest {

    private final AtomicLong nanos = new AtomicLong();
    private final CaffeineChatMemoryRepository repository = new CaffeineChatMemoryRepository(nanos::get);

    private static final List<Message> EXCHANGE = List.of(new UserMessage("oi"), new AssistantMessage("olá"));

    private void advanceMinutes(long minutes) {
        nanos.addAndGet(minutes * 60_000_000_000L);
    }

    @Test
    void savedConversation_isReadBack() {
        repository.saveAll("u1", EXCHANGE);

        assertThat(repository.findByConversationId("u1")).containsExactlyElementsOf(EXCHANGE);
        assertThat(repository.findConversationIds()).containsExactly("u1");
    }

    @Test
    void conversationIdleFor30Minutes_isGone() {
        repository.saveAll("u1", EXCHANGE);

        advanceMinutes(30);

        assertThat(repository.findByConversationId("u1")).isEmpty();
    }

    @Test
    void readingTheConversation_keepsItAlive() {
        repository.saveAll("u1", EXCHANGE);

        advanceMinutes(20);
        repository.findByConversationId("u1");
        advanceMinutes(20);

        assertThat(repository.findByConversationId("u1")).hasSize(2);
    }

    @Test
    void savedList_isACopy_soLaterChangesByTheCallerDoNotLeakIn() {
        List<Message> messages = new java.util.ArrayList<>(EXCHANGE);
        repository.saveAll("u1", messages);

        messages.clear();

        assertThat(repository.findByConversationId("u1")).hasSize(2);
    }

    @Test
    void delete_removesTheConversation() {
        repository.saveAll("u1", EXCHANGE);

        repository.deleteByConversationId("u1");

        assertThat(repository.findByConversationId("u1")).isEmpty();
    }

    @Test
    void blankConversationId_isRejected() {
        assertThatThrownBy(() -> repository.saveAll(" ", EXCHANGE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void update_keepsOnlyWhatTheChangeReturns() {
        repository.saveAll("u1", EXCHANGE);

        repository.update("u1", messages -> messages.subList(0, 1));

        assertThat(repository.findByConversationId("u1")).extracting(Message::getText).containsExactly("oi");
    }

    @Test
    void update_changeReturningNothing_removesTheConversation() {
        repository.saveAll("u1", EXCHANGE);

        repository.update("u1", messages -> List.of());

        assertThat(repository.findConversationIds()).isEmpty();
    }

    @Test
    void update_conversationThatDoesNotExist_staysAbsent() {
        repository.update("u1", messages -> EXCHANGE);

        assertThat(repository.findConversationIds()).isEmpty();
    }
}
