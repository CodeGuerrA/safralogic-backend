package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;

/**
 * A memória real (advisors e sessão de verdade, modelo falso, nenhuma chamada paga): a recusa de escopo não deixa
 * rastro no prompt seguinte, a troca normal continua e uma conversa não enxerga a outra.
 */
class SessionConversationMemoryAdapterTest {

    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(InMemorySessionRepository.builder().build())
            .build();
    private final SessionConversationMemoryAdapter adapter = new SessionConversationMemoryAdapter(sessions);

    /** Uma pergunta ao agente, em streaming como o chat; devolve o texto de cada mensagem que o modelo recebeu. */
    private List<String> ask(CapturingChatModel model, String conversationId, String question) {
        ChatClient agent = ChatClient.builder(model)
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessions))
                .build();
        agent.prompt()
                .user(question)
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, conversationId))
                .stream()
                .content()
                .collectList()
                .block();
        return model.prompts().get(model.prompts().size() - 1).getInstructions().stream()
                .map(Message::getText)
                .toList();
    }

    @Test
    void refusedExchange_afterForgetting_neverReachesTheNextPrompt_butTheEarlierOneDoes() {
        ask(new CapturingChatModel("Uma visita, em 12/05."), "u1", "quais visitas o talhão 3 teve?");
        ask(new CapturingChatModel("[[FORA_", "DO_ESCOPO]]"), "u1", "agende uma pulverização");

        adapter.forgetLastExchangeAnsweredWith("u1", OutOfScope.MARKER);

        assertThat(ask(new CapturingChatModel("ok"), "u1", "e o talhão 4?")).containsExactly(
                "quais visitas o talhão 3 teve?", "Uma visita, em 12/05.", "e o talhão 4?");
    }

    @Test
    void refusalMarker_isNeverStored_evenBeforeForgetting() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", "agende uma pulverização");

        assertThat(sessions.getMessages("u1")).extracting(Message::getText).doesNotContain(OutOfScope.MARKER);
    }

    @Test
    void forget_whenTheRefusalWasTheOnlyExchange_leavesNothingForTheNextPrompt() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", "agende uma pulverização");

        adapter.forgetLastExchangeAnsweredWith("u1", OutOfScope.MARKER);

        assertThat(ask(new CapturingChatModel("ok"), "u1", "oi")).containsExactly("oi");
    }

    @Test
    void forget_whenTheLastQuestionWasAnswered_changesNothing() {
        ask(new CapturingChatModel("olá"), "u1", "oi");

        adapter.forgetLastExchangeAnsweredWith("u1", OutOfScope.MARKER);

        assertThat(ask(new CapturingChatModel("ok"), "u1", "tudo bem?")).containsExactly("oi", "olá", "tudo bem?");
    }

    @Test
    void forget_withoutAConversation_changesNothingAndDoesNotFail() {
        adapter.forgetLastExchangeAnsweredWith("ninguem", OutOfScope.MARKER);

        assertThat(sessions.findById("ninguem")).isNull();
    }

    @Test
    void forget_touchesOnlyThatConversation() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u2", "agende uma pulverização");
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", "agende uma pulverização");

        adapter.forgetLastExchangeAnsweredWith("u1", OutOfScope.MARKER);

        assertThat(sessions.getActiveMessages("u2")).extracting(Message::getText)
                .containsExactly("agende uma pulverização");
    }

    @Test
    void conversations_doNotShareHistory() {
        ask(new CapturingChatModel("segredo do usuário 1"), "u1", "minha senha é X");

        assertThat(ask(new CapturingChatModel("ok"), "u2", "oi")).containsExactly("oi");
    }

    @Test
    void window_keepsOnlyTheLast20Messages_withoutCuttingATurnInTheMiddle() {
        for (int i = 1; i <= 12; i++) {
            ask(new CapturingChatModel("r" + i), "u1", "p" + i);
        }

        List<String> prompt = ask(new CapturingChatModel("ok"), "u1", "p13");

        // 12 trocas guardadas (24 mensagens): voltam as 20 últimas (p3..r12) mais a pergunta nova.
        assertThat(prompt).hasSize(21).startsWith("p3", "r3").endsWith("p12", "r12", "p13");
    }
}
