package com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitEditRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitScheduleRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitSearchResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.visit.application.facade.VisitAssistantAccess;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.RequiredArgsConstructor;

/** Visitas técnicas pelo chat: consulta, PROPOSTA de agendamento e de edição do texto (grava só no Confirmar). */
@Component
@RequiredArgsConstructor
public class VisitTools {

    /** As visitas mais recentes que a busca devolve ao modelo. */
    private static final int MAX_VISITS = 20;

    /** O mesmo limite do título no cadastro de visita do web ({@code CreateVisitRequest}). */
    private static final int MAX_TITLE = 255;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final VisitAssistantAccess visitAssistant;
    private final FieldNameResolver fieldNameResolver;
    private final ToolCallEventBus toolCallEventBus;
    private final ActionProposer pendingActionService;
    private final ActiveCycleLookup activeCycleLookup;
    private final FlowCloser flowStateService;

    @Tool(description = "Lists the technical visits (visitas técnicas) of a field given its name, with title, date, status (OPEN or FINALIZED) and the texts of the visit. The ID is for internal use by the AI and should NEVER be shown to the user. Use it before proposing an edit, to find the visit. If the field name matches none or several, the options are shown to the user as buttons. When several visits are returned and the person did not say which one, they are also shown as buttons: ask which one in one short sentence.")
    public VisitSearchResult listVisitsByField(
            @ToolParam(required = false, description = "The name (identification) of the field. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_FIELD_VISITS, call -> {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
            if (!resolution.found()) {
                return VisitSearchResult.note(Choices.offerFields(toolCallEventBus, requestId, call, fieldName,
                        resolution.candidates(), resolution.message(), label -> "Listar as visitas " + Choices.ref("do talhão", label)));
            }
            List<VisitToolResult> visits = visitAssistant
                    .listByField(resolution.field().getId(), PageRequest.of(0, MAX_VISITS), userId).getContent()
                    .stream().map(VisitToolResult::from).toList();
            if (visits.isEmpty()) {
                // O talhão existe: o modelo diz que não há visita e o que pedir, sem perguntar o talhão de novo.
                String name = resolution.field().getIdentification();
                return VisitSearchResult.note(NameRefs.named("O talhão", name)
                        + " ainda não tem visitas técnicas. Para agendar a "
                        + "primeira, peça: \"Agende uma visita " + NameRefs.named("no talhão", name) + "\".");
            }
            // Mais de uma: o quadro de botões, cada um com a visita e o pedido da pessoa.
            String identification = resolution.field().getIdentification();
            Choices.offerInRequest(toolCallEventBus, requestId, ExtractUtils.userMessage(toolContext), visits,
                    VisitToolResult::title,
                    visit -> "Visita " + visit.title() + (visit.date() == null ? "" : " de " + visit.date().format(DATE))
                            + " " + NameRefs.named("do talhão", identification),
                    visit -> visit.date() == null ? null : visit.date().format(DATE));
            return VisitSearchResult.of(visits);
        });
    }

    @Tool(description = "Proposes changes to the text of an OPEN technical visit: title, diagnosis, activities or next steps. Nothing is saved: the user must click Confirmar on the card shown in the chat (and can undo afterwards). Get the visit ID from listVisitsByField. Send only the fields that change. A finalized visit cannot be edited.")
    public String editVisit(VisitEditRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.EDIT_VISIT, call -> {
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
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link,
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

    @Tool(description = "Proposes scheduling a technical visit (visita técnica) to a field: the visit is created OPEN on the given date, with a short title saying what it is for. Nothing is saved: the user must click Confirmar on the card shown in the chat. The visit keeps only the date, not a time of day. The field needs a season (safra) in progress. If the field name matches none or several, the options are shown to the user as buttons. Date format: YYYY-MM-DD.")
    public String scheduleVisit(VisitScheduleRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.SCHEDULE_VISIT, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            // Quebra de linha ou espaço repetido no título viraria linha torta no cartão e na ficha da visita.
            String title = request.title() == null ? "" : request.title().strip().replaceAll("\\s+", " ");
            if (title.isEmpty()) {
                return call.fail("Informe para que é a visita: o texto vira o título dela.");
            }
            if (title.length() > MAX_TITLE) {
                return call.fail("O título da visita deve ter no máximo " + MAX_TITLE + " caracteres.");
            }
            Optional<LocalDate> parsed = parseDate(request.date());
            if (parsed.isEmpty()) {
                return call.fail("Data da visita inválida: use o formato AAAA-MM-DD.");
            }
            LocalDate date = parsed.get();

            // Só os talhões do usuário entram na busca; nome sem par ou ambíguo vira botões de escolha.
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, request.fieldName());
            if (!resolution.found()) {
                // O título e a data já foram dados e conferidos: o botão os leva, para não se perderem.
                return Choices.offerFields(toolCallEventBus, requestId, call, request.fieldName(),
                        resolution.candidates(), resolution.message(),
                        label -> "Agendar a visita " + Choices.quote(title) + " " + Choices.ref("no talhão", label) + " para "
                                + date.format(DATE));
            }
            Field field = resolution.field();
            Optional<Cycle> active = activeCycleLookup.findActiveCycle(field.getId(), userId);
            if (active.isEmpty()) {
                return call.fail(NameRefs.named("O talhão", field.getIdentification())
                        + " não tem safra em andamento. Inicie a safra na ficha do talhão para agendar a visita.");
            }
            Cycle cycle = active.get();
            if (cycle.getStartDate() != null && date.isBefore(cycle.getStartDate())) {
                return call.fail("A data é anterior ao início da safra " + cycle.getName() + ", em "
                        + cycle.getStartDate().format(DATE) + ".");
            }
            if (cycle.getEndDate() != null && date.isAfter(cycle.getEndDate())) {
                return call.fail("A data é posterior ao fim previsto da safra " + cycle.getName() + ", em "
                        + cycle.getEndDate().format(DATE) + ".");
            }

            // A safra vai explícita: o módulo de visitas confere de novo o dono, a safra aberta e o período.
            // A chave de envio torna a criação idempotente, mesmo se o Confirmar chegar duas vezes.
            CreateVisitDomainRequest create = new CreateVisitDomainRequest(field.getId(), userId, title, date,
                    null, null, null, null, UUID.randomUUID(), cycle.getId(), null);
            String when = date.format(DATE);
            String link = "/talhoes/" + field.getId() + "?aba=visitas";
            // Ordem do cartão: Visita, Fazenda, Talhão, Safra, Data. Sem fazenda legível, a linha some.
            List<String> summary = new ArrayList<>();
            summary.add("Visita: " + title);
            fieldNameResolver.farmNameOf(userId, field).ifPresent(farm -> summary.add("Fazenda: " + farm));
            summary.add("Talhão: " + field.getIdentification());
            summary.add("Safra: " + cycle.getName());
            summary.add("Data: " + when);
            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.SCHEDULE, summary, link, () -> {
                        visitAssistant.createVisit(create);
                        return ActionResult.saved("Visita " + title + " agendada "
                                + NameRefs.named("no talhão", field.getIdentification()) + " para " + when + ".", link);
                    }));
            if (refused != null) {
                return refused;
            }
            // A coleta do agendamento acaba aqui: o que falta é o clique, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            return ToolReplies.awaitingConfirmation("agendamento da visita " + title + " "
                    + NameRefs.named("no talhão", field.getIdentification()));
        });
    }

    private static Optional<LocalDate> parseDate(String text) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(text.strip()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
