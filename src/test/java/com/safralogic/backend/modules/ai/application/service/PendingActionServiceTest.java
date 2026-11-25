package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.domain.model.UndoPlan;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeinePendingActionStore;
import com.safralogic.backend.shared.exception.DomainRuleException;

/**
 * Nada que o assistente propõe é gravado antes do clique do dono: dono errado e ação vencida respondem
 * "não encontrada", o duplo clique grava uma vez, a nova proposta troca a anterior e o desfazer devolve o
 * estado lido na hora de gravar.
 */
class PendingActionServiceTest {

    private static final String OWNER = "kc-dono";

    private final PendingActionFixtures.Setup setup = PendingActionFixtures.setup();
    private final PendingActionService service = setup.service;

    /** Recusa de regra do domínio, como a que a fachada lança (safra encerrada, operação finalizada). */
    private static DomainRuleException rule(String message) {
        return new DomainRuleException("test.rule", message) {
        };
    }

    private PendingAction propose(String owner, AtomicInteger writes) {
        return service.propose(owner, owner, ActionType.CREATE, List.of("Produtor: Ana"), null, () -> {
            writes.incrementAndGet();
            return ActionResult.saved("Produtor Ana cadastrado.", "/produtores/1");
        });
    }

    @Test
    void proposing_writesNothing_untilTheOwnerConfirms() {
        AtomicInteger writes = new AtomicInteger();

        propose(OWNER, writes);

        assertThat(writes).hasValue(0);
    }

    @Test
    void confirm_runsTheCommandOnce_andReturnsTheSavedOutcome() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);

        ActionOutcome outcome = service.confirm(action.id(), OWNER);

        assertThat(writes).hasValue(1);
        assertThat(outcome.status()).isEqualTo(ActionStatus.SAVED);
        assertThat(outcome.message()).isEqualTo("Produtor Ana cadastrado.");
        assertThat(outcome.link()).isEqualTo("/produtores/1");
        assertThat(outcome.undoActionId()).isNull();
    }

    @Test
    void anotherUsersAction_isNotFound_andIsNotConsumed() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);

        assertThatThrownBy(() -> service.confirm(action.id(), "kc-outro"))
                .isInstanceOf(PendingActionNotFoundException.class);
        assertThatThrownBy(() -> service.cancel(action.id(), "kc-outro"))
                .isInstanceOf(PendingActionNotFoundException.class);

        assertThat(writes).hasValue(0);
        // O dono ainda confirma: a tentativa alheia não derrubou a ação dele.
        assertThat(service.confirm(action.id(), OWNER).status()).isEqualTo(ActionStatus.SAVED);
        assertThat(writes).hasValue(1);
    }

    @Test
    void unknownId_isNotFound() {
        assertThatThrownBy(() -> service.confirm(UUID.randomUUID(), OWNER))
                .isInstanceOf(PendingActionNotFoundException.class);
    }

    @Test
    void expiredAction_isNotFound_andWritesNothing() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);
        // Mesmo armazenamento, relógio 10 minutos depois: a validade vale no serviço, não só no cache.
        PendingActionService later = new PendingActionService(setup.store,
                Clock.fixed(PendingActionFixtures.NOW.plus(Duration.ofMinutes(10)), ZoneOffset.UTC),
                (conversationId, text) -> {
                });

        assertThatThrownBy(() -> later.confirm(action.id(), OWNER)).isInstanceOf(PendingActionNotFoundException.class);

        assertThat(writes).hasValue(0);
    }

    @Test
    void actionJustBeforeItsExpiry_stillConfirms() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);
        PendingActionService almost = new PendingActionService(setup.store,
                Clock.fixed(PendingActionFixtures.NOW.plus(Duration.ofMinutes(10)).minusSeconds(1), ZoneOffset.UTC),
                (conversationId, text) -> {
                });

        assertThat(almost.confirm(action.id(), OWNER).status()).isEqualTo(ActionStatus.SAVED);
    }

    @Test
    void doubleConfirm_writesOnce_andTheSecondIsNotFound() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);

        service.confirm(action.id(), OWNER);

        assertThatThrownBy(() -> service.confirm(action.id(), OWNER)).isInstanceOf(PendingActionNotFoundException.class);
        assertThat(writes).hasValue(1);
    }

    @Test
    void concurrentConfirms_writeExactlyOnce() throws Exception {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);
        int clicks = 8;
        var pool = java.util.concurrent.Executors.newFixedThreadPool(clicks);
        var ready = new java.util.concurrent.CountDownLatch(clicks);
        var go = new java.util.concurrent.CountDownLatch(1);
        AtomicInteger notFound = new AtomicInteger();
        try {
            List<java.util.concurrent.Future<?>> running = new java.util.ArrayList<>();
            for (int i = 0; i < clicks; i++) {
                running.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        service.confirm(action.id(), OWNER);
                    } catch (PendingActionNotFoundException e) {
                        notFound.incrementAndGet();
                    }
                    return null;
                }));
            }
            ready.await();
            go.countDown();
            for (var f : running) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(writes).hasValue(1);
        assertThat(notFound).hasValue(clicks - 1);
    }

    @Test
    void aNewProposal_replacesThePreviousOneOfTheSameOwner() {
        AtomicInteger firstWrites = new AtomicInteger();
        AtomicInteger secondWrites = new AtomicInteger();
        PendingAction first = propose(OWNER, firstWrites);
        PendingAction second = propose(OWNER, secondWrites);

        assertThatThrownBy(() -> service.confirm(first.id(), OWNER)).isInstanceOf(PendingActionNotFoundException.class);
        service.confirm(second.id(), OWNER);

        assertThat(firstWrites).hasValue(0);
        assertThat(secondWrites).hasValue(1);
    }

    @Test
    void proposalsOfDifferentOwners_doNotReplaceEachOther() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction mine = propose(OWNER, writes);
        PendingAction theirs = propose("kc-outro", writes);

        service.confirm(mine.id(), OWNER);
        service.confirm(theirs.id(), "kc-outro");

        assertThat(writes).hasValue(2);
    }

    @Test
    void cancel_writesNothing_andTheActionIsGone() {
        AtomicInteger writes = new AtomicInteger();
        PendingAction action = propose(OWNER, writes);

        ActionOutcome outcome = service.cancel(action.id(), OWNER);

        assertThat(outcome.status()).isEqualTo(ActionStatus.CANCELLED);
        assertThat(writes).hasValue(0);
        assertThatThrownBy(() -> service.confirm(action.id(), OWNER)).isInstanceOf(PendingActionNotFoundException.class);
    }

    @Test
    void businessErrorFromTheFacade_becomesFailedWithTheSystemMessage_notAnException() {
        PendingAction action = service.propose(OWNER, OWNER, ActionType.RESCHEDULE, List.of("x"), null, () -> {
            throw rule("Operação já finalizada não pode ser reagendada.");
        });

        ActionOutcome outcome = service.confirm(action.id(), OWNER);

        assertThat(outcome.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(outcome.message()).contains("Operação já finalizada não pode ser reagendada.");
        assertThat(outcome.undoActionId()).isNull();
    }

    @Test
    void unexpectedError_becomesFailedWithAFixedMessage_withoutLeakingTheDetail() {
        PendingAction action = service.propose(OWNER, OWNER, ActionType.CREATE, List.of("x"), null, () -> {
            throw new IllegalStateException("could not execute statement; SQL [insert into secret_table]");
        });

        ActionOutcome outcome = service.confirm(action.id(), OWNER);

        assertThat(outcome.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(outcome.message()).doesNotContain("secret_table").contains("Tente novamente");
    }

    /** Estado da "base" que o teste edita e desfaz. */
    private final AtomicReference<String> storedName = new AtomicReference<>("Fazenda Antiga");

    private PendingAction proposeRename() {
        return service.propose(OWNER, OWNER, ActionType.UPDATE, List.of("Nome: Fazenda Antiga → Fazenda Nova"), "/fazendas/1",
                () -> {
                    String before = storedName.getAndSet("Fazenda Nova");
                    return ActionResult.savedWithUndo("Fazenda atualizada.", "/fazendas/1",
                            new UndoPlan(List.of("Voltar para " + before), () -> {
                                storedName.set(before);
                                return ActionResult.saved("Fazenda voltou ao nome anterior.", "/fazendas/1");
                            }));
                });
    }

    @Test
    void undo_restoresThePreviousState_throughAnActionOfTheSameOwner() {
        PendingAction action = proposeRename();

        ActionOutcome saved = service.confirm(action.id(), OWNER);
        assertThat(storedName.get()).isEqualTo("Fazenda Nova");
        assertThat(saved.undoActionId()).isNotNull();

        ActionOutcome undone = service.undo(saved.undoActionId(), OWNER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        assertThat(storedName.get()).isEqualTo("Fazenda Antiga");
        assertThat(undone.undoActionId()).isNull();
    }

    @Test
    void undo_ofAnotherUser_isNotFound_andRestoresNothing() {
        ActionOutcome saved = service.confirm(proposeRename().id(), OWNER);

        assertThatThrownBy(() -> service.undo(saved.undoActionId(), "kc-outro"))
                .isInstanceOf(PendingActionNotFoundException.class);

        assertThat(storedName.get()).isEqualTo("Fazenda Nova");
    }

    @Test
    void undo_twice_restoresOnce() {
        ActionOutcome saved = service.confirm(proposeRename().id(), OWNER);
        service.undo(saved.undoActionId(), OWNER);

        assertThatThrownBy(() -> service.undo(saved.undoActionId(), OWNER))
                .isInstanceOf(PendingActionNotFoundException.class);
    }

    @Test
    void theTwoEndpointsDoNotSwapKinds_aProposalIsNotUndoableAndAnUndoIsNotConfirmable() {
        PendingAction proposal = proposeRename();

        assertThatThrownBy(() -> service.undo(proposal.id(), OWNER)).isInstanceOf(PendingActionNotFoundException.class);
        // A tentativa errada não consumiu a proposta.
        ActionOutcome saved = service.confirm(proposal.id(), OWNER);

        assertThatThrownBy(() -> service.confirm(saved.undoActionId(), OWNER))
                .isInstanceOf(PendingActionNotFoundException.class);
        assertThat(service.undo(saved.undoActionId(), OWNER).status()).isEqualTo(ActionStatus.UNDONE);
    }

    @Test
    void failedUndo_isReportedAsFailed() {
        PendingAction action = service.propose(OWNER, OWNER, ActionType.UPDATE, List.of("x"), null,
                () -> ActionResult.savedWithUndo("ok", null, new UndoPlan(List.of("voltar"), () -> {
                    throw rule("Não dá mais para voltar.");
                })));
        ActionOutcome saved = service.confirm(action.id(), OWNER);

        ActionOutcome undone = service.undo(saved.undoActionId(), OWNER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(undone.message()).contains("Não dá mais para voltar.");
    }

    @Test
    void storeIsKeyedByOwner_soTheOwnersIdIsTheOnlyWayIn() {
        CaffeinePendingActionStore store = new CaffeinePendingActionStore();
        PendingAction action = PendingAction.proposal(OWNER, OWNER, ActionType.CREATE, List.of("x"), null,
                () -> ActionResult.saved("ok", null), PendingActionFixtures.NOW, Duration.ofMinutes(10));
        store.save(action);

        assertThat(store.takeIfOwner(action.id(), "kc-outro", action.kind())).isEmpty();
        assertThat(store.takeIfOwner(action.id(), OWNER, action.kind())).contains(action);
        assertThat(store.takeIfOwner(action.id(), OWNER, action.kind())).isEmpty();
    }

    @Test
    void undoThatFindsTheRecordChanged_failsWithTheConflictMessage_andIsNotRetriable() {
        PendingAction action = service.propose(OWNER, OWNER, ActionType.UPDATE, List.of("x"), null,
                () -> ActionResult.savedWithUndo("ok", null, new UndoPlan(List.of("voltar"), () -> {
                    throw new UndoConflictException();
                })));
        ActionOutcome saved = service.confirm(action.id(), OWNER);

        ActionOutcome undone = service.undo(saved.undoActionId(), OWNER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(undone.message()).isEqualTo("O registro mudou depois da alteração; o desfazer foi cancelado.");
        assertThatThrownBy(() -> service.undo(saved.undoActionId(), OWNER))
                .isInstanceOf(PendingActionNotFoundException.class);
    }

    @Test
    void aNewProposalArrivingDuringTheWrite_isNeverOverwrittenByTheUndo() {
        AtomicReference<PendingAction> newer = new AtomicReference<>();
        PendingAction first = service.propose(OWNER, OWNER, ActionType.UPDATE, List.of("primeira"), null, () -> {
            // Enquanto grava, a pessoa já tem outra proposta esperando o clique dela.
            newer.set(propose(OWNER, new AtomicInteger()));
            return ActionResult.savedWithUndo("ok", null, new UndoPlan(List.of("voltar"),
                    () -> ActionResult.saved("voltou", null)));
        });

        ActionOutcome saved = service.confirm(first.id(), OWNER);

        assertThat(saved.status()).isEqualTo(ActionStatus.SAVED);
        assertThat(saved.undoActionId()).as("sem desfazer: o espaço da pessoa é da proposta nova").isNull();
        assertThat(service.confirm(newer.get().id(), OWNER).status()).isEqualTo(ActionStatus.SAVED);
    }

    @Test
    void theValidityIsOneConstantSharedByTheServiceAndTheStore() {
        PendingAction action = propose(OWNER, new AtomicInteger());

        assertThat(Duration.between(PendingActionFixtures.NOW, action.expiresAt()))
                .isEqualTo(PendingAction.VALIDITY).isEqualTo(Duration.ofMinutes(10));
    }
}
