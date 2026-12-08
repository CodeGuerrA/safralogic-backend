package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.port.ConversationLine;
import com.safralogic.backend.modules.ai.application.port.ConversationLine.Speaker;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * A memória real (advisors e sessão de verdade, modelo falso, nenhuma chamada paga): a recusa de escopo não deixa
 * rastro no prompt seguinte, a troca normal continua e uma conversa não enxerga a outra.
 */
class SessionConversationMemoryAdapterTest {

    private static final String REFUSED = "agende uma pulverização";

    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(InMemorySessionRepository.builder().build())
            .build();
    private final SessionConversationMemoryAdapter adapter = new SessionConversationMemoryAdapter(sessions);

    /** Uma pergunta ao agente, em streaming como o chat; devolve o texto de cada mensagem que o modelo recebeu. */
    private List<String> ask(CapturingChatModel model, String conversationId, String question) {
        ChatClient agent = ChatClient.builder(model)
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessions, DocumentMaskingFixtures.advisor()))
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
    void forgetUnansweredQuestion_refusedExchange_naoVoltaAoPromptMasATrocaAnteriorVolta() {
        ask(new CapturingChatModel("Uma visita, em 12/05."), "u1", "quais visitas o talhão 3 teve?");
        ask(new CapturingChatModel("[[FORA_", "DO_ESCOPO]]"), "u1", "agende uma pulverização");

        adapter.forgetUnansweredQuestion("u1", REFUSED);

        assertThat(ask(new CapturingChatModel("ok"), "u1", "e o talhão 4?")).containsExactly(
                "quais visitas o talhão 3 teve?", "Uma visita, em 12/05.", "e o talhão 4?");
    }

    @Test
    void advisors_refusalMarker_nuncaEGravadoNemAntesDeEsquecer() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", "agende uma pulverização");

        assertThat(sessions.getMessages("u1")).extracting(Message::getText).doesNotContain(OutOfScope.MARKER);
    }

    @Test
    void forgetUnansweredQuestion_refusalWasTheOnlyExchange_naoDeixaNadaNoPromptSeguinte() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", "agende uma pulverização");

        adapter.forgetUnansweredQuestion("u1", REFUSED);

        assertThat(ask(new CapturingChatModel("ok"), "u1", "oi")).containsExactly("oi");
    }

    @Test
    void forgetUnansweredQuestion_lastQuestionAnswered_naoMudaNada() {
        ask(new CapturingChatModel("olá"), "u1", "oi");

        adapter.forgetUnansweredQuestion("u1", "oi");

        assertThat(ask(new CapturingChatModel("ok"), "u1", "tudo bem?")).containsExactly("oi", "olá", "tudo bem?");
    }

    @Test
    void forgetUnansweredQuestion_withoutAConversation_naoMudaNadaESemFalhar() {
        adapter.forgetUnansweredQuestion("ninguem", REFUSED);

        assertThat(sessions.findById("ninguem")).isNull();
    }

    @Test
    void forgetUnansweredQuestion_otherRequestOfTheSamePersonInProgress_tiraSoAPerguntaRecusada() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", REFUSED);
        sessions.appendMessage("u1", new UserMessage("e o talhão 4?")); // outro pedido, ainda sem resposta

        adapter.forgetUnansweredQuestion("u1", REFUSED);

        assertThat(sessions.getActiveMessages("u1")).extracting(Message::getText).containsExactly("e o talhão 4?");
    }

    @Test
    void forgetUnansweredQuestion_twoConversations_mexeSoNaIndicada() {
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u2", "agende uma pulverização");
        ask(new CapturingChatModel("[[FORA_DO_ESCOPO]]"), "u1", "agende uma pulverização");

        adapter.forgetUnansweredQuestion("u1", REFUSED);

        assertThat(sessions.getActiveMessages("u2")).extracting(Message::getText)
                .containsExactly("agende uma pulverização");
    }

    @Test
    void advisors_twoConversations_naoCompartilhamHistorico() {
        ask(new CapturingChatModel("segredo do usuário 1"), "u1", "minha senha é X");

        assertThat(ask(new CapturingChatModel("ok"), "u2", "oi")).containsExactly("oi");
    }

    @Test
    void advisors_moreThanTheWindow_mantemSoAsUltimas40SemCortarUmTurno() {
        for (int i = 1; i <= 22; i++) {
            ask(new CapturingChatModel("r" + i), "u1", "p" + i);
        }

        List<String> prompt = ask(new CapturingChatModel("ok"), "u1", "p23");

        // 22 trocas guardadas (44 mensagens): voltam as 40 últimas (p3..r22) mais a pergunta nova.
        assertThat(prompt).hasSize(ConversationMemoryAdvisors.WINDOW + 1).startsWith("p3", "r3")
                .endsWith("p22", "r22", "p23");
    }

    @Test
    void recentMessages_unknownConversation_isEmpty() {
        assertThat(adapter.recentMessages("ninguem", 12)).isEmpty();
    }

    @Test
    void recentMessages_moreThanTheLimit_returnsTheLastOnesOldestFirstWithWhoSpoke() {
        ask(new CapturingChatModel("r1"), "u1", "p1");
        ask(new CapturingChatModel("r2"), "u1", "p2");
        adapter.addAssistantNote("u1", "nota");

        assertThat(adapter.recentMessages("u1", 3)).containsExactly(
                new ConversationLine(Speaker.PERSON, "p2"), new ConversationLine(Speaker.ASSISTANT, "r2"),
                new ConversationLine(Speaker.ASSISTANT, "nota"));
    }
}
