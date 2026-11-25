package com.safralogic.backend.modules.ai.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.exception.StaleProposalException;
import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;
import com.safralogic.backend.modules.ai.domain.model.ActionCommand;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.domain.port.PendingActionPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Nada que o assistente propõe é gravado antes do clique do dono. As ferramentas só PROPÕEM (guardam o
 * comando aqui); confirmar, cancelar e desfazer chegam pelo endpoint, só com o id da ação.
 *
 * <p>
 * Regras: uma ação por pessoa (a nova troca a anterior); validade de {@link PendingAction#VALIDITY}; a retirada é atômica e
 * confere o dono, então duplo clique grava uma vez e a ação de outra pessoa responde como inexistente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PendingActionService implements ActionProposer {

    /** O resumo do cartão que entra na nota do cancelamento: poucas linhas, as que a pessoa já viu. */
    private static final int NOTE_SUMMARY_LINES = 6;

    private final PendingActionPort port;
    private final Clock clock;
    private final ConversationNotes conversationNotes;

    @Override
    public PendingAction propose(String userId, String conversationId, ActionType type, List<String> summaryLines,
            String link, ActionCommand command) {
        PendingAction action = PendingAction.proposal(userId, conversationId, type, summaryLines, link, command,
                clock.instant(), PendingAction.VALIDITY);
        port.save(action);
        log.info("Ação do assistente proposta: id={}, type={}, userId={}", action.id(), type, userId);
        return action;
    }

    /** Grava o que foi proposto. */
    public ActionOutcome confirm(UUID id, String userId) {
        return run(take(id, userId, PendingActionKind.PROPOSAL), userId);
    }

    /**
     * Descarta a proposta sem gravar nada e deixa na conversa do especialista que a fez a nota de que a pessoa
     * recusou: sem ela, o modelo não sabe do cancelamento e propõe a mesma coisa no turno seguinte.
     */
    public ActionOutcome cancel(UUID id, String userId) {
        PendingAction action = take(id, userId, PendingActionKind.PROPOSAL);
        log.info("Ação do assistente cancelada: id={}, type={}, userId={}", action.id(), action.type(), userId);
        rememberCancellation(action);
        return ActionOutcome.cancelled();
    }

    /** A memória fora do ar nunca desfaz o cancelamento: a proposta já saiu do armazenamento. */
    private void rememberCancellation(PendingAction action) {
        try {
            conversationNotes.addAssistantNote(action.conversationId(), cancellationNote(action));
        } catch (RuntimeException e) {
            log.warn("Nota do cancelamento não gravada na memória: id={}, type={}", action.id(), action.type(), e);
        }
    }

    /** Em inglês, como os prompts; só o que estava no cartão (montado pelo servidor, nunca texto do modelo). */
    private static String cancellationNote(PendingAction action) {
        String card = String.join("; ", action.summaryLines().stream().limit(NOTE_SUMMARY_LINES).toList());
        return "The person cancelled the " + action.type() + " proposal shown on the confirmation card (" + card
                + "). Nothing was saved. Do NOT propose it again unless the person makes a new request for it.";
    }

    /** Devolve o registro ao estado anterior, com a ação inversa guardada na hora da gravação. */
    public ActionOutcome undo(UUID id, String userId) {
        return run(take(id, userId, PendingActionKind.UNDO), userId);
    }

    private PendingAction take(UUID id, String userId, PendingActionKind kind) {
        Instant now = clock.instant();
        PendingAction action = port.takeIfOwner(id, userId, kind)
                .filter(found -> !found.isExpiredAt(now))
                .orElse(null);
        if (action == null) {
            // Inexistente, vencida, já usada ou de outra pessoa: o log distingue o pedido, a resposta não.
            log.warn("Ação do assistente não encontrada: id={}, kind={}, userId={}", id, kind, userId);
            throw new PendingActionNotFoundException();
        }
        return action;
    }

    private ActionOutcome run(PendingAction action, String userId) {
        try {
            ActionResult result = action.command().execute();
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
