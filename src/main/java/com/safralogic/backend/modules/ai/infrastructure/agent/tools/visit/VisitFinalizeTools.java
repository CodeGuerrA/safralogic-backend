package com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.UndoPlan;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.facade.VisitFinalizer;
import com.safralogic.backend.modules.visit.application.facade.VisitReopener;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.RequiredArgsConstructor;

/**
 * Finalizar uma visita técnica pelo chat. Só PROPÕE; finaliza no Confirmar, com o dono do contexto do servidor. O
 * Desfazer reabre a visita, mas só se ela continua finalizada com o mesmo fim que a ação gravou: se outra coisa
 * mexeu nela no meio, reabrir apagaria o que veio depois.
 */
@Component
@RequiredArgsConstructor
public class VisitFinalizeTools {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ToolCallEventBus toolCallEventBus;
    private final VisitFinalizer visitFinalizer;
    private final VisitReopener visitReopener;
    private final ActionProposer pendingActionService;

    @Tool(description = "Proposes FINALIZING an OPEN technical visit (visita técnica): it gets the end date and time of the moment the user confirms and can no longer be edited. Nothing is saved: the user must click Confirmar on the card shown in the chat (and can undo afterwards, which reopens it). Get the visit ID from listVisitsByField (it is for internal use and must NEVER be shown to the user). Use when the user says: \"finalize a visita\", \"encerre a visita de hoje do talhão 1\".")
    public String finalizeVisit(
            @ToolParam(description = "The ID of the visit, taken from listVisitsByField.") Long visitId,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.FINALIZE_VISIT, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            if (visitId == null) {
                return call.fail("Diga qual visita finalizar: busque as visitas do talhão primeiro.");
            }
            // Pela fachada: confere o dono do talhão da visita; visita alheia responde como inexistente.
            Visit current = visitFinalizer.findById(visitId, userId);
            if (current.getStatus() == VisitStatus.FINALIZED) {
                return call.fail("Essa visita já está finalizada.");
            }

            List<String> summary = new ArrayList<>();
            summary.add("Visita: " + current.getTitle());
            if (current.getDate() != null) {
                summary.add("Data: " + current.getDate().format(DATE));
            }
            summary.add("Término: no momento em que você confirmar");
            summary.add("Depois de finalizada, a visita não pode mais ser editada");

            String link = "/talhoes/" + current.getFieldId() + "?aba=visitas";
            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                            ActionType.UPDATE, summary, link, () -> finalizeNow(userId, visitId, current.getTitle(), link)));
            if (refused != null) {
                return refused;
            }
            return ToolReplies.awaitingConfirmation("finalização da visita " + current.getTitle());
        });
    }

    private ActionResult finalizeNow(String userId, Long visitId, String title, String link) {
        Visit done = visitFinalizer.finalizeVisit(new FinalizeVisitDomainRequest(visitId), userId);
        UndoPlan undo = new UndoPlan(List.of("Reabrir a visita " + title + " para voltar a editá-la"), () -> {
            // A conferência do fim roda dentro do serviço, sobre a visita travada: outra edição no meio recusa a volta.
            try {
                visitReopener.reopenVisit(visitId, userId, done.getEndDate(), done.getEndTime());
            } catch (VisitBusinessException e) {
                if (e.getVisitErrorCode() == VisitErrorCode.VISIT_FINISH_CHANGED) {
                    throw new UndoConflictException();
                }
                throw e;
            }
            return ActionResult.saved("Visita " + title + " reaberta.", link);
        });
        return ActionResult.savedWithUndo("Visita " + title + " finalizada.", link, undo);
    }
}
