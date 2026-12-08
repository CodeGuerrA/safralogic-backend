package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationSessionConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.SessionConversationMemoryAdapter;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeinePendingActionStore;

/**
 * Cancelar uma proposta tem de ficar na memória do especialista que a fez: sem isso, no turno seguinte o modelo
 * não sabe que a pessoa recusou e propõe a mesma coisa de novo. A memória é a sessão de verdade (a cadeia de
 * repositórios da configuração) e o adaptador de notas é o real, como no {@code ConversationNotesPromptTest}.
 */
class PendingActionCancelMemoryTest {

    private static final String OWNER = "kc-dono";

    private SessionService sessions;
    private PendingActionService service;

    @BeforeEach
    void setUp() {
        sessions = DefaultSessionService.builder()
                .sessionRepository(new ConversationSessionConfig().conversationSessionRepository(Clock.systemUTC()))
                .build();
        service = new PendingActionService(new CaffeinePendingActionStore(),
                Clock.fixed(PendingActionFixtures.NOW, ZoneOffset.UTC), new SessionConversationMemoryAdapter(sessions));
    }

    /** O que a conversa guarda hoje; vazio quando ela nem foi criada. */
    private List<Message> messagesOf(String conversationId) {
        return sessions.findById(conversationId) == null ? List.of() : sessions.getMessages(conversationId);
    }

    private void say(String conversationId, Message message) {
        sessions.findOrCreate(CreateSessionRequest.builder().id(conversationId).build());
        sessions.appendMessage(conversationId, message);
    }

    private PendingAction proposeReschedule(String conversationId) {
        return service.propose(OWNER, conversationId, ActionType.RESCHEDULE,
                List.of("Operação: Plantio de soja", "Talhão: Talhão 1", "Nova data: 12/12/2026"), "/operacoes/7",
                () -> ActionResult.saved("ok", null));
    }

    @Test
    void cancel_proposal_leavesAnAssistantNoteInTheConversationOfTheSpecialistThatProposed() {
        PendingAction action = proposeReschedule(OWNER);

        service.cancel(action.id(), OWNER);

        List<Message> messages = messagesOf(OWNER);
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0)).isInstanceOf(AssistantMessage.class);
        assertThat(messages.get(0).getMessageType()).isEqualTo(MessageType.ASSISTANT);
    }

    @Test
    void cancel_proposal_theNoteSaysThePersonDiscardedAndNotToProposeAgainUnlessAsked() {
        PendingAction action = proposeReschedule(OWNER);

        service.cancel(action.id(), OWNER);

        assertThat(messagesOf(OWNER).get(0).getText())
                .contains("descartou")
                .contains("Nada foi gravado")
                .contains("a menos que ela peça");
    }

    @Test
    void cancel_proposal_theNoteCarriesOnlyWhatWasOnTheCard() {
        PendingAction action = proposeReschedule(OWNER);

        service.cancel(action.id(), OWNER);

        assertThat(messagesOf(OWNER).get(0).getText())
                .contains("remarcação")
                .contains("Operação: Plantio de soja")
                .contains("Talhão: Talhão 1")
                .contains("Nova data: 12/12/2026")
                .doesNotContain(OWNER)
                .doesNotContain("/operacoes/7");
    }

    @Test
    void cancel_proposalOfAnotherConversation_writesTheNoteThere_notInTheUsers() {
        PendingAction action = proposeReschedule("OPERATION_" + OWNER);

        service.cancel(action.id(), OWNER);

        assertThat(messagesOf("OPERATION_" + OWNER)).hasSize(1);
        assertThat(messagesOf(OWNER)).isEmpty();
    }

    @Test
    void cancel_afterMoreMessagesOfTheSpecialist_theNoteStaysInTheConversationLog() {
        PendingAction action = proposeReschedule(OWNER);
        say(OWNER, new UserMessage("remarque o plantio para 12/12"));
        service.cancel(action.id(), OWNER);

        say(OWNER, new UserMessage("e o talhão 2?"));
        say(OWNER, new AssistantMessage("Qual operação?"));

        assertThat(messagesOf(OWNER)).extracting(Message::getText)
                .anyMatch(text -> text.contains("descartou"));
    }

    @Test
    void cancel_ofAnotherPersonsAction_writesNoNote_andTheActionStaysWithTheOwner() {
        PendingAction action = proposeReschedule(OWNER);

        assertThatThrownBy(() -> service.cancel(action.id(), "kc-outro"))
                .isInstanceOf(PendingActionNotFoundException.class);

        assertThat(messagesOf(OWNER)).isEmpty();
        assertThat(messagesOf("kc-outro")).isEmpty();
        assertThat(service.confirm(action.id(), OWNER).status()).isEqualTo(ActionStatus.SAVED);
    }

    @Test
    void confirm_writesTheConfirmationNote_notACancellation() {
        PendingAction action = proposeReschedule(OWNER);

        service.confirm(action.id(), OWNER);

        assertThat(messagesOf(OWNER)).extracting(Message::getText).singleElement().asString()
                .contains("confirmou")
                .doesNotContain("descartou");
    }

    @Test
    void cancel_whenTheMemoryFails_stillCancelsTheProposal() {
        ConversationNotes broken = (conversationId, text) -> {
            throw new IllegalStateException("memória fora do ar");
        };
        PendingActionService withBrokenMemory = new PendingActionService(new CaffeinePendingActionStore(),
                Clock.fixed(PendingActionFixtures.NOW, ZoneOffset.UTC), broken);
        PendingAction action = withBrokenMemory.propose(OWNER, OWNER, ActionType.CREATE, List.of("Produtor: Ana"),
                null, () -> ActionResult.saved("ok", null));

        assertThat(withBrokenMemory.cancel(action.id(), OWNER).status()).isEqualTo(ActionStatus.CANCELLED);
        assertThatThrownBy(() -> withBrokenMemory.confirm(action.id(), OWNER))
                .isInstanceOf(PendingActionNotFoundException.class);
    }
}
