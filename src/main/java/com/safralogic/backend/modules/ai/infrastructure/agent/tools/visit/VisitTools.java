package com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.PendingActionService;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitEditRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitSearchResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.visit.application.facade.VisitAssistantAccess;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.RequiredArgsConstructor;

/** Visitas técnicas pelo chat: consulta e PROPOSTA de edição do texto (grava só no Confirmar). */
@Component
@RequiredArgsConstructor
public class VisitTools {

    /** As visitas mais recentes que a busca devolve ao modelo. */
    private static final int MAX_VISITS = 20;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final VisitAssistantAccess visitAssistant;
    private final FieldNameResolver fieldNameResolver;
    private final ToolCallEventBus toolCallEventBus;
    private final PendingActionService pendingActionService;

    @Tool(description = "Lists the technical visits (visitas técnicas) of a field given its name, with title, date, status (OPEN or FINALIZED) and the texts of the visit. The ID is for internal use by the AI and should NEVER be shown to the user. Use it before proposing an edit, to find the visit. If the field name matches none or several, the options are shown to the user as buttons.")
    public VisitSearchResult listVisitsByField(String fieldName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, "listVisitsByField", call -> {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
            if (!resolution.found()) {
                return VisitSearchResult.note(Choices.offerFields(toolCallEventBus, requestId, call, fieldName,
                        resolution.candidates(), resolution.message()));
            }
            List<VisitToolResult> visits = visitAssistant
                    .listByField(resolution.field().getId(), PageRequest.of(0, MAX_VISITS), userId).getContent()
                    .stream().map(VisitToolResult::from).toList();
            return VisitSearchResult.of(visits);
        });
    }

    @Tool(description = "Proposes changes to the text of an OPEN technical visit: title, diagnosis, activities or next steps. Nothing is saved: the user must click Confirmar on the card shown in the chat (and can undo afterwards). Get the visit ID from listVisitsByField. Send only the fields that change. A finalized visit cannot be edited.")
    public String editVisit(VisitEditRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, "editVisit", call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            // Pela fachada: confere o dono do talhão da visita; visita alheia responde como inexistente.
            Visit current = visitAssistant.findById(request.visitId(), userId);
            if (current.getStatus() == VisitStatus.FINALIZED) {
                return call.fail("Visita já finalizada não pode ser editada.");
            }

            List<Edits.Field<Visit>> fields = List.of(
                    Edits.text("title", "Título", Visit::getTitle, request.title()),
                    Edits.text("diagnosis", "Diagnóstico", Visit::getDiagnosis, request.diagnosis()),
                    Edits.text("activities", "Atividades", Visit::getActivities, request.activities()),
                    Edits.text("nextSteps", "Próximos passos", Visit::getNextSteps, request.nextSteps()));
            List<String> changes = Edits.lines(current, fields);
            if (changes.isEmpty()) {
                return call.fail("Nada para alterar: os dados informados são iguais aos atuais ou não foram informados.");
            }
            // A data identifica a visita no cartão, já que duas visitas podem ter o mesmo título.
            List<String> summary = new ArrayList<>();
            summary.add("Visita: " + current.getTitle());
            if (current.getDate() != null) {
                summary.add("Data: " + current.getDate().format(DATE));
            }
            summary.addAll(changes);

            Long id = current.getId();
            String link = "/talhoes/" + current.getFieldId() + "?aba=visitas";
            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ActionType.UPDATE, summary, link,
                    ReversibleEdit.<Visit>of(
                            () -> visitAssistant.findById(id, userId), current, fields,
                            // Itens diagnósticos e fotos nulos: a fachada não mexe neles.
                            (base, values) -> visitAssistant.updateVisit(new UpdateVisitDomainRequest(id,
                                    values.of("title", base.getTitle()),
                                    values.of("diagnosis", base.getDiagnosis()),
                                    values.of("activities", base.getActivities()),
                                    values.of("nextSteps", base.getNextSteps()), null, null), userId),
                            "Visita " + (request.title() == null || request.title().isBlank()
                                    ? current.getTitle() : request.title().strip()) + " atualizada.",
                            "Voltar a visita " + current.getTitle() + " ao texto anterior",
                            "Visita " + current.getTitle() + " voltou ao texto anterior.", link)));
            if (refused != null) {
                return refused;
            }
            return ToolReplies.awaitingConfirmation("edição da visita " + current.getTitle());
        });
    }
}
