package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationLabels.operationsLink;
import static com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationLabels.whenOf;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.UndoPlan;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FinalizeOperationToolRequest;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationCompleter;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Concluir a operação pelo chat. Só PROPÕE; a gravação acontece no Confirmar, com o dono do contexto do servidor
 * (o modelo nunca informa o usuário), e o Desfazer reabre a operação só se ninguém mexeu nela desde então.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationCompletionTools {

    private static final int MAX_NOTES_LENGTH = 2000;

    private final ToolCallEventBus toolCallEventBus;
    private final OperationCompleter operations;
    private final OwnedFieldFinder fieldFinder;
    private final ActionProposer pendingActionService;
    private final FlowCloser flowStateService;

    @Tool(description = """
            Proposes marking a PENDING operation as done (concluir/finalizar), recording what was done in the field.
            Nothing is saved: the user must click Confirmar on the card shown in the chat (and can undo afterwards,
            which reopens the operation). Concluding uses up the stock of the inputs linked to the operation.
            Use when the user says an operation was carried out: "apliquei hoje", "já colhi o Talhão Norte", "conclua o plantio".
            The report completionNotes (what was done) is MANDATORY and must come from the user: if they did not say it,
            ASK before calling the tool; never invent it. Use searchPendingOperationsByField first to get the operation ID.
            If there is more than one pending operation, ask which one. Never show the ID to the user.
            """)
    public String finalizeOperation(FinalizeOperationToolRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.FINALIZE_OPERATION, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                String notes = request.completionNotes() == null ? "" : request.completionNotes().strip();
                if (notes.isEmpty()) {
                    return call.fail("Pergunte à pessoa o que foi feito na operação: o relato é obrigatório para concluir.");
                }
                if (notes.length() > MAX_NOTES_LENGTH) {
                    return call.fail("O relato aceita até " + MAX_NOTES_LENGTH + " caracteres: peça um texto mais curto.");
                }
                // Relê pela fachada: confere o dono (404 se for de outra conta) e traz o estado atual.
                Operation current = operations.findOperationById(request.operationId(), userId);
                if (current.getStatus() == OperationStatus.COMPLETED) {
                    return call.fail("Essa operação já está concluída. Nada para propor.");
                }
                Field field = fieldFinder.findFieldById(current.getFieldId(), userId);

                Long operationId = current.getId();
                String link = operationsLink(field.getId());
                String what = current.getType().getDescription() + " " + NameRefs.named("no talhão", field.getIdentification());
                List<String> summary = List.of("Operação: " + what,
                        "Data prevista: " + whenOf(current.getDate(), current.getTime()),
                        "Situação: Pendente → Concluída",
                        "O que foi feito: " + notes);

                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link, () -> finalizeNow(operationId, userId, notes, what, link)));
                if (refused != null) {
                    return refused;
                }
                // A coleta do relato acaba aqui: o que falta é o clique, sem depender do texto do modelo.
                flowStateService.clearFlow(userId);
                return ToolReplies.awaitingConfirmation("conclusão de " + what);
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao concluir a operação", e);
        }
    }

    /** O Confirmar: conclui e entrega o Desfazer, que reabre a operação (o estoque baixado volta pelo estorno). */
    private ActionResult finalizeNow(Long operationId, String userId, String notes, String what, String link) {
        Operation before = operations.findOperationById(operationId, userId);
        if (before.getStatus() == OperationStatus.COMPLETED) {
            return ActionResult.saved("Nada foi alterado: a operação já estava concluída.", link);
        }
        operations.finalizeOperation(operationId, userId, notes);

        UndoPlan undo = new UndoPlan(
                List.of("Reabrir a operação: volta para pendente e o estoque dos insumos baixados é estornado."), () -> {
                    Operation now = operations.findOperationById(operationId, userId);
                    // Só desfaz o que ESTA ação fez: se foi reaberta e concluída de novo com outro relato, não mexe.
                    if (now.getStatus() != OperationStatus.COMPLETED || !notes.equals(now.getCompletionNotes())) {
                        throw new UndoConflictException();
                    }
                    operations.reopenOperation(operationId, userId);
                    return ActionResult.saved("Operação reaberta: " + what + " voltou para pendente.", link);
                });
        return ActionResult.savedWithUndo("Operação concluída: " + what + ".", link, undo);
    }

}
