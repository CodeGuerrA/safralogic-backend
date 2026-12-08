package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * A nota de retomada tem de chegar ao prompt do especialista no turno seguinte. A memória é a de verdade (a cadeia
 * de repositórios da configuração, os advisors e a sessão), só o modelo é falso: nenhuma chamada paga.
 */
class ConversationNotesPromptTest {

    private static final String NOTE = "Retomando a tarefa. Já informado: Fazenda Esperança. Falta: Área.";

    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(new ConversationSessionConfig().conversationSessionRepository(Clock.systemUTC()))
            .build();

    private ConversationNotes notes() {
        return new SessionConversationMemoryAdapter(sessions);
    }

    /** Uma pergunta ao agente, em streaming como o chat; devolve as mensagens que o modelo recebeu. */
    private List<Message> ask(String question) {
        CapturingChatModel model = new CapturingChatModel("ok");
        ChatClient.builder(model)
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessions, DocumentMaskingFixtures.advisor()))
                .build()
                .prompt()
                .user(question)
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "u1"))
                .stream()
                .content()
                .collectList()
                .block();
        return model.prompts().get(model.prompts().size() - 1).getInstructions();
    }

    @Test
    void addAssistantNote_noteBeforeTheNextTurn_reachesThePromptAsAnAssistantMessageBeforeTheQuestion() {
        notes().addAssistantNote("u1", NOTE);

        List<Message> prompt = ask("12 hectares");

        assertThat(prompt).extracting(Message::getText).containsExactly(NOTE, "12 hectares");
        assertThat(prompt).extracting(Message::getMessageType).containsExactly(MessageType.ASSISTANT, MessageType.USER);
    }

    @Test
    void addAssistantNote_afterALongDetour_stillReachesThePromptInsideTheWindow() {
        for (int i = 1; i <= 25; i++) {
            ask("desvio " + i);
        }
        notes().addAssistantNote("u1", NOTE);

        List<Message> prompt = ask("12 hectares");

        assertThat(prompt).extracting(Message::getText).contains(NOTE);
        // A janela não corta turno ao meio: a nota passa a fazer parte do último turno e o alinhamento puxa uma
        // mensagem a mais; com a pergunta de agora, no máximo a janela mais dois.
        assertThat(prompt).hasSizeLessThanOrEqualTo(ConversationMemoryAdvisors.WINDOW + 2);
    }

    @Test
    void addAssistantNote_twoConversations_oneDoesNotSeeTheOthersNote() {
        notes().addAssistantNote("u2", NOTE);

        assertThat(ask("oi")).extracting(Message::getText).containsExactly("oi");
    }
}
