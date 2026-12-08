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
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.exception.InvalidActionInputException;
import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionInput;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.domain.model.UndoPlan;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationSessionConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.SessionConversationMemoryAdapter;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.DocumentInputCommand;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeinePendingActionStore;

/**
 * Toda decisão tomada num cartão (confirmar, descartar, desfazer) fica na memória do especialista que propôs, como
 * nota do assistente: sem ela, o modelo não sabe o que a pessoa decidiu e propõe de novo o descartado, ou trata como
 * vigente o que foi desfeito (o cartão "Remarcação" desfeito, 07/12, a que o assistente respondeu "essa já é a data
 * que acabamos de propor"). A memória é a sessão de verdade e o adaptador de notas é o real.
 */
class CardDecisionMemoryTest {

    private static final String OWNER = "kc-dono";
    private static final String CPF = "529.982.247-25";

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

    private List<String> notesOf(String conversationId) {
        return sessions.findById(conversationId) == null ? List.of()
                : sessions.getMessages(conversationId).stream().filter(AssistantMessage.class::isInstance)
                        .map(Message::getText).toList();
    }

    private String lastNoteOf(String conversationId) {
        List<String> notes = notesOf(conversationId);
        assertThat(notes).isNotEmpty();
        return notes.get(notes.size() - 1);
    }

    /** O cartão do print de 07/12: remarcação do Plantio, com volta para a data anterior. */
    private PendingAction proposeReschedule(String conversationId, Runnable onUndo) {
        return service.propose(OWNER, conversationId, ActionType.RESCHEDULE,
                List.of("Operação: Plantio", "Talhão: Talhão 01", "De: 13/11/2026 07:00", "Para: 09/12/2026 14:00"),
                "/operacoes/7",
                () -> ActionResult.savedWithUndo("Operação remarcada.", "/operacoes/7",
                        new UndoPlan(List.of("Voltar a operação para 13/11/2026 07:00"), () -> {
                            onUndo.run();
                            return ActionResult.saved("Operação voltou para 13/11/2026 07:00.", "/operacoes/7");
                        })));
    }

    @Test
    void confirm_saved_leavesANoteThatThePersonConfirmedAndItWasSaved() {
        PendingAction action = proposeReschedule(OWNER, () -> {
        });

        service.confirm(action.id(), OWNER);

        assertThat(lastNoteOf(OWNER))
                .startsWith("[Cartão]")
                .contains("confirmou")
                .contains("gravad")
                .contains("Para: 09/12/2026 14:00")
                .doesNotContain("/operacoes/7");
    }

    @Test
    void confirm_whenTheWriteFails_leavesANoteThatNothingWasSaved_withoutTheErrorText() {
        PendingAction action = service.propose(OWNER, OWNER, ActionType.CREATE, List.of("Fazenda: Boa Vista"), null,
                () -> {
                    throw new IllegalStateException("erro interno com dado " + CPF);
                });

        assertThat(service.confirm(action.id(), OWNER).status()).isEqualTo(ActionStatus.FAILED);

        assertThat(lastNoteOf(OWNER))
                .startsWith("[Cartão]")
                .contains("Fazenda: Boa Vista")
                .contains("nada foi gravado")
                .doesNotContain("erro interno")
                .doesNotContain("529");
    }

    @Test
    void confirm_withTheDocumentTypedOnTheCard_theNoteNeverCarriesTheDocument() {
        PendingAction action = service.proposeWithInput(OWNER, OWNER, ActionType.CREATE,
                List.of("Produtor: Ana", "E-mail: ana@exemplo.com"), null,
                DocumentInputCommand.of(DocumentMaskingFixtures.documentCheck(),
                        document -> ActionResult.saved("Produtor Ana cadastrado.", "/produtores/1")));

        service.confirm(action.id(), OWNER, new ActionInput(CPF));

        String note = lastNoteOf(OWNER);
        assertThat(note).contains("Produtor: Ana").doesNotContain("529").doesNotContain("52998224725");
    }

    @Test
    void confirm_withAnInvalidDocument_isRefusedBeforeTheDecision_andLeavesNoNote() {
        PendingAction action = service.proposeWithInput(OWNER, OWNER, ActionType.CREATE, List.of("Produtor: Ana"),
                null, DocumentInputCommand.of(DocumentMaskingFixtures.documentCheck(),
                        document -> ActionResult.saved("ok", null)));

        assertThatThrownBy(() -> service.confirm(action.id(), OWNER, new ActionInput("529.982.247-26")))
                .isInstanceOf(InvalidActionInputException.class);

        assertThat(notesOf(OWNER)).isEmpty();
    }

    @Test
    void cancel_leavesANoteThatOnlyThisCardWasDiscarded_andNotToProposeItAgainUnlessAsked() {
        PendingAction action = service.propose(OWNER, OWNER, ActionType.CREATE,
                List.of("Produtor: Ana", "E-mail: ana@exemplo.com"), null, () -> ActionResult.saved("ok", null));

        service.cancel(action.id(), OWNER);

        assertThat(lastNoteOf(OWNER))
                .startsWith("[Cartão]")
                .contains("descartou")
                .contains("Produtor: Ana")
                .contains("Nada foi gravado")
                .contains("Vale só para este cartão")
                .contains("continua")
                .contains("a menos que ela peça");
    }

    /** O caso do print: confirmou a remarcação e desfez; o assistente tem de saber que ela não vale mais. */
    @Test
    void undo_done_leavesANoteThatItWasUndone_andThatAnewRequestGetsANewProposal() {
        PendingAction action = proposeReschedule(OWNER, () -> {
        });
        ActionOutcome saved = service.confirm(action.id(), OWNER);

        assertThat(service.undo(saved.undoActionId(), OWNER).status()).isEqualTo(ActionStatus.UNDONE);

        assertThat(lastNoteOf(OWNER))
                .startsWith("[Cartão]")
                .contains("desfez")
                .contains("Voltar a operação para 13/11/2026 07:00")
                .contains("não vale mais")
                .contains("proponha de novo");
    }

    @Test
    void undo_refusedBecauseTheRecordChanged_leavesANoteThatTheChangeIsStillSaved() {
        PendingAction action = proposeReschedule(OWNER, () -> {
            throw new UndoConflictException();
        });
        ActionOutcome saved = service.confirm(action.id(), OWNER);

        assertThat(service.undo(saved.undoActionId(), OWNER).status()).isEqualTo(ActionStatus.FAILED);

        assertThat(lastNoteOf(OWNER))
                .startsWith("[Cartão]")
                .contains("não foi desfeit")
                .contains("continua gravad");
    }

    @Test
    void everyDecision_goesToTheConversationOfTheSpecialistThatProposed_notToTheUsers() {
        PendingAction action = proposeReschedule("OPERATION_" + OWNER, () -> {
        });
        ActionOutcome saved = service.confirm(action.id(), OWNER);
        service.undo(saved.undoActionId(), OWNER);

        assertThat(notesOf("OPERATION_" + OWNER)).hasSize(2);
        assertThat(notesOf(OWNER)).isEmpty();
    }
}
