package com.safralogic.backend.modules.ai.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.exception.InvalidActionInputException;
import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.exception.StaleProposalException;
import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;
import com.safralogic.backend.modules.ai.domain.model.ActionCommand;
import com.safralogic.backend.modules.ai.domain.model.ActionInput;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.InputActionCommand;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.domain.port.PendingActionPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Nada que o assistente propõe é gravado antes do clique do dono. As ferramentas só PROPÕEM (guardam o
 * comando aqui); confirmar, cancelar e desfazer chegam pelo endpoint, só com o id da ação. O confirmar traz também o
 * que a pessoa digitou no cartão, quando a ação pede ({@link PendingAction#requiredInput()}), como o CPF/CNPJ que não
 * pode passar pelo modelo.
 *
 * <p>
 * Regras: uma ação por pessoa (a nova troca a anterior); validade de {@link PendingAction#VALIDITY}; a retirada é atômica e
 * confere o dono, então duplo clique grava uma vez e a ação de outra pessoa responde como inexistente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PendingActionService implements ActionProposer {

    private final PendingActionPort port;
    private final Clock clock;
    private final ConversationNotes conversationNotes;

    @Override
    public PendingAction propose(String userId, String conversationId, ActionType type, List<String> summaryLines,
            String link, ActionCommand command) {
        return keep(PendingAction.proposal(userId, conversationId, type, summaryLines, link, command,
                clock.instant(), PendingAction.VALIDITY));
    }

    @Override
    public PendingAction proposeWithInput(String userId, String conversationId, ActionType type,
            List<String> summaryLines, String link, InputActionCommand command) {
        return keep(PendingAction.proposalWithInput(userId, conversationId, type, summaryLines, link, command,
                clock.instant(), PendingAction.VALIDITY));
    }

    private PendingAction keep(PendingAction action) {
        port.save(action);
        log.info("Ação do assistente proposta: id={}, type={}, requiredInput={}, userId={}", action.id(),
                action.type(), action.requiredInput(), action.ownerId());
        return action;
    }

    /** Grava o que foi proposto, sem nada digitado no cartão. */
    public ActionOutcome confirm(UUID id, String userId) {
        return confirm(id, userId, ActionInput.NONE);
    }

    /**
     * Grava o que foi proposto com o que a pessoa digitou no cartão. A entrada é conferida ANTES de a ação sair do
     * armazenamento: se falta ou não serve, a resposta é 400 e a ação continua esperando, para ela corrigir. A ação
     * que não pede entrada ignora o que vier.
     */
    public ActionOutcome confirm(UUID id, String userId, ActionInput input) {
        PendingAction waiting = find(id, userId, PendingActionKind.PROPOSAL);
        if (!waiting.command().accepts(input)) {
            // Sem o valor digitado no log: só o que faltou.
            log.warn("Entrada do cartão recusada: id={}, requiredInput={}, userId={}", id, waiting.requiredInput(),
                    userId);
            throw new InvalidActionInputException(waiting.requiredInput());
        }
        PendingAction action = take(id, userId, PendingActionKind.PROPOSAL);
        ActionOutcome outcome = run(action, userId, input);
        rememberDecision(action, CardDecisionNote.confirmed(action, outcome));
        return outcome;
    }

    /** Descarta a proposta sem gravar nada. */
    public ActionOutcome cancel(UUID id, String userId) {
        PendingAction action = take(id, userId, PendingActionKind.PROPOSAL);
        log.info("Ação do assistente cancelada: id={}, type={}, userId={}", action.id(), action.type(), userId);
        rememberDecision(action, CardDecisionNote.cancelled(action));
        return ActionOutcome.cancelled();
    }

    /** Devolve o registro ao estado anterior, com a ação inversa guardada na hora da gravação. */
    public ActionOutcome undo(UUID id, String userId) {
        PendingAction action = take(id, userId, PendingActionKind.UNDO);
        ActionOutcome outcome = run(action, userId, ActionInput.NONE);
        rememberDecision(action, CardDecisionNote.undone(action, outcome));
        return outcome;
    }

    /**
     * Toda decisão do cartão fica na conversa do especialista que propôs ({@link PendingAction#conversationId()},
     * guardada na proposta): sem a nota, o modelo não sabe o que a pessoa decidiu e propõe de novo o descartado ou
     * trata como vigente o que foi desfeito. A memória fora do ar nunca desfaz a decisão, que já aconteceu.
     */
    private void rememberDecision(PendingAction action, String note) {
        try {
            conversationNotes.addAssistantNote(action.conversationId(), note);
        } catch (RuntimeException e) {
            log.warn("Nota da decisão do cartão não gravada na memória: id={}, type={}, kind={}", action.id(),
                    action.type(), action.kind(), e);
        }
    }

    private PendingAction take(UUID id, String userId, PendingActionKind kind) {
        return valid(port.takeIfOwner(id, userId, kind), id, userId, kind);
    }

    /** Como {@link #take}, sem retirar: a ação continua esperando o clique. */
    private PendingAction find(UUID id, String userId, PendingActionKind kind) {
        return valid(port.findIfOwner(id, userId, kind), id, userId, kind);
    }

    private PendingAction valid(Optional<PendingAction> found, UUID id, String userId, PendingActionKind kind) {
        Instant now = clock.instant();
        PendingAction action = found.filter(candidate -> !candidate.isExpiredAt(now)).orElse(null);
        if (action == null) {
            // Inexistente, vencida, já usada ou de outra pessoa: o log distingue o pedido, a resposta não.
            log.warn("Ação do assistente não encontrada: id={}, kind={}, userId={}", id, kind, userId);
            throw new PendingActionNotFoundException();
        }
        return action;
    }

    private ActionOutcome run(PendingAction action, String userId, ActionInput input) {
        try {
            ActionResult result = action.command().execute(input);
            log.info("Ação do assistente executada: id={}, type={}, kind={}, userId={}", action.id(), action.type(),
                    action.kind(), userId);
            if (action.kind() == PendingActionKind.UNDO) {
                return ActionOutcome.undone(result.message(), result.link());
            }
            return ActionOutcome.saved(result.message(), result.link(), keepUndo(action, result));
        } catch (UndoConflictException e) {
            log.warn("Desfazer cancelado, registro mudou: id={}, type={}, userId={}", action.id(), action.type(),
                    userId);
            return ActionOutcome.failed(e.getMessage());
        } catch (StaleProposalException e) {
            log.warn("Proposta vencida, registro mudou: id={}, type={}, userId={}", action.id(), action.type(),
                    userId);
            return ActionOutcome.failed(e.getMessage());
        } catch (RuntimeException e) {
            log.warn("Ação do assistente falhou: id={}, type={}, kind={}, userId={}", action.id(), action.type(),
                    action.kind(), userId);
            return ActionOutcome.failed(UserFacingError.of("Não foi possível concluir", e));
        }
    }

    /**
     * Guarda a ação inversa, também do dono e pelo mesmo prazo da proposta, e devolve o id dela. Nulo se não há volta ou se o
     * dono já fez outra proposta durante a gravação: a proposta nova nunca é sobrescrita.
     */
    private UUID keepUndo(PendingAction done, ActionResult result) {
        if (result.undo() == null) {
            return null;
        }
        PendingAction undo = PendingAction.undoOf(done.ownerId(), done.conversationId(), done.type(), result.undo(),
                result.link(), clock.instant(), PendingAction.VALIDITY);
        return port.saveIfAbsent(undo) ? undo.id() : null;
    }
}
