package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

/** Esquecer a troca recusada tira a pergunta e a recusa, e mais nada; sem recusa guardada, nada muda. */
class SpringAiConversationMemoryAdapterTest {

    private static final String MARKER = "[[FORA_DO_ESCOPO]]";

    private final CaffeineChatMemoryRepository repository = new CaffeineChatMemoryRepository();
    private final ChatMemory memory = MessageWindowChatMemory.builder().chatMemoryRepository(repository).build();
    private final SpringAiConversationMemoryAdapter adapter = new SpringAiConversationMemoryAdapter(repository);

    @Test
    void forget_removesTheRefusalAndTheQuestionThatCausedIt_andKeepsTheEarlierExchange() {
        memory.add("u1", List.of(new UserMessage("quais visitas o talhão 3 teve?"),
                new AssistantMessage("Uma visita, em 12/05.")));
        memory.add("u1", List.of(new UserMessage("agende uma pulverização"), new AssistantMessage(MARKER)));

        adapter.forgetLastExchangeAnsweredWith("u1", MARKER);

        assertThat(memory.get("u1")).extracting(Message::getText)
                .containsExactly("quais visitas o talhão 3 teve?", "Uma visita, em 12/05.");
    }

    @Test
    void forget_whenTheRefusalWasTheOnlyExchange_leavesTheConversationEmpty() {
        memory.add("u1", List.of(new UserMessage("agende uma pulverização"), new AssistantMessage(MARKER)));

        adapter.forgetLastExchangeAnsweredWith("u1", MARKER);

        assertThat(memory.get("u1")).isEmpty();
    }

    @Test
    void forget_withoutARefusalStored_changesNothing() {
        List<Message> exchange = List.of(new UserMessage("oi"), new AssistantMessage("olá"));
        memory.add("u1", exchange);

        adapter.forgetLastExchangeAnsweredWith("u1", MARKER);

        assertThat(memory.get("u1")).extracting(Message::getText).containsExactly("oi", "olá");
    }

    @Test
    void forget_touchesOnlyThatConversation() {
        memory.add("u2", List.of(new UserMessage("agende uma pulverização"), new AssistantMessage(MARKER)));

        adapter.forgetLastExchangeAnsweredWith("u1", MARKER);

        assertThat(memory.get("u2")).hasSize(2);
    }
}
