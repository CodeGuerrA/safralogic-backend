package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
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
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import static com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationLabels.operationsLink;
import static com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationLabels.whenOf;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationByFieldNameCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationDetailsToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationSearchResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationAssistantAccess;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OperationTools {

    /** O talhão é opcional: sem ele, a ferramenta mostra os talhões em botões, em vez da pergunta em texto. */
    private static final String FIELD_NAME = "The name (identification) of the field. If the person did not say, "
            + "call without it: the tool shows the person's fields as buttons. Never ask in text which field.";

    private final ToolCallEventBus toolCallEventBus;
    private final OperationAssistantAccess operationAssistant;
    private final FieldNameResolver fieldNameResolver;
    private final ActiveCycleLookup activeCycleLookup;
    private final OwnedFieldFinder fieldFinder;
    private final ActionProposer pendingActionService;
    private final FlowCloser flowStateService;
    private final Clock clock;

    @Tool(description = "Searches for pending/scheduled operations for a specific field by its name. Returns a list of pending operations with details like type, date, time and ID. The ID is for internal use by the AI and should NEVER be shown to the user. When several are returned and the person did not say which one, they are also shown as buttons: ask which one in one short sentence, without listing them again. When \"note\" is filled, the field was not identified and the fields were shown as buttons: answer with the note in one short sentence, never list the fields in text.")
    public OperationSearchResult<OperationAIPendingResponse> searchPendingOperationsByField(
            @ToolParam(required = false, description = FIELD_NAME) String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        String message = ExtractUtils.userMessage(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.SEARCH_PENDING_OPERATIONS, call -> {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
            if (!resolution.found()) {
                // O pedido da pessoa ("reagende o plantio") vai no botão: o clique continua o que ela pediu.
                return OperationSearchResult.note(Choices.offerFields(toolCallEventBus, requestId, call, fieldName,
                        resolution.candidates(), resolution.message(), label -> NameRefs.isMissing(message)
                                ? "Liste as operações pendentes " + Choices.ref("do talhão", label)
                                : message.strip().replaceAll("[.?!]+$", "") + " " + Choices.ref("no talhão", label)));
            }
            // O nome do cadastro, e só o talhão dele: a busca do módulo diferencia acento e traz o "Talhão 10" junto.
            Field field = resolution.field();
            List<OperationAIPendingResponse> pending = operationAssistant
                    .listPendingByFieldName(field.getIdentification(), userId).stream()
                    .filter(operation -> sameName(operation.fieldName(), field.getIdentification())).toList();
            // Mais de uma: o quadro de botões, cada um com a operação e o pedido da pessoa.
            Choices.offerInRequest(toolCallEventBus, requestId, ExtractUtils.userMessage(toolContext), pending,
                    OperationTools::when, operation -> when(operation) + " " + NameRefs.named("no talhão", operation.fieldName()),
                    operation -> null);
            return OperationSearchResult.of(pending);
        });
    }

    @Tool(description = "Proposes a new date and time for an existing pending operation. Nothing is saved: the user must click Confirmar on the card shown in the chat (and can undo afterwards). Use searchPendingOperationsByField first to get the correct operation ID if not sure. Date format: YYYY-MM-DD, Time format: HH:mm.")
    public String rescheduleOperation(
            RescheduleOperationRequest request,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.RESCHEDULE_OPERATION, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                LocalDate date = LocalDate.parse(request.newDate());
                LocalTime time = LocalTime.parse(request.newTime());
                // Relê pela fachada: confere o dono e traz data e hora atuais para o antes e depois.
                Operation current = operationAssistant.findOperationById(request.operationId(), userId);
                if (current.getStatus() == OperationStatus.COMPLETED) {
                    return call.fail("Operação já finalizada não pode ser reagendada.");
                }
                if (date.equals(current.getDate()) && time.equals(current.getTime())) {
                    return call.fail("Nada para alterar: a operação já está nesse dia e horário.");
                }
                Field field = fieldFinder.findFieldById(current.getFieldId(), userId);

                Long operationId = current.getId();
                String link = operationsLink(field.getId());
                String what = current.getType().getDescription() + " " + NameRefs.named("no talhão", field.getIdentification());
                List<String> summary = List.of("Operação: " + what,
                        "De: " + whenOf(current.getDate(), current.getTime()),
                        "Para: " + whenOf(date, time));

                List<Edits.Field<Operation>> fields = List.of(
                        Edits.value("date", "Data", Operation::getDate, date),
                        Edits.value("time", "Hora", Operation::getTime, time));
                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.RESCHEDULE, summary, link,
                        ReversibleEdit.<Operation>of(
                                () -> operationAssistant.findOperationById(operationId, userId), current, fields,
                                (base, values) -> operationAssistant.rescheduleOperation(operationId, userId,
                                        values.of("date", base.getDate()), values.of("time", base.getTime())),
                                "Operação reagendada para " + whenOf(date, time) + ".",
                                "Voltar a operação para " + whenOf(current.getDate(), current.getTime()),
                                "Operação voltou para " + whenOf(current.getDate(), current.getTime()) + ".",
                                link)));
                if (refused != null) {
                    return refused;
                }
                return ToolReplies.awaitingConfirmation("reagendamento de " + what);
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao reagendar operação", e);
        }
    }

    // Ferramenta para meu agente listar as operações de um talhão pelo nome.
    @Tool(description = "Lists all agricultural operations (activities/history) for a specific field (talhão) given its identification name. This is essential when a user asks about the history, activities, or what has been done in a specific field. It returns comprehensive details including operation type, date, time, situation (Pendente or Concluída), field identification, farm name, and location. An empty list means the field has no operation yet: say so and offer to schedule one; never ask which field again. When \"note\" is filled, the field was not identified and the fields were shown as buttons: answer with the note in one short sentence, never list the fields in text.")
    public OperationSearchResult<OperationDetailsToolResult> listOperationsByFieldName(
            @ToolParam(required = false, description = FIELD_NAME) String fieldName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_FIELD_OPERATIONS, call -> {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
            if (!resolution.found()) {
                return OperationSearchResult.note(Choices.offerFields(toolCallEventBus, requestId, call, fieldName,
                        resolution.candidates(), resolution.message(),
                        label -> "Liste as operações " + Choices.ref("do talhão", label)));
            }
            // O nome do cadastro, e só o talhão dele (o nome e a fazenda): a busca do módulo diferencia acento e
            // traz o "Talhão 10" e o talhão de mesmo nome da outra fazenda junto.
            Field field = resolution.field();
            String farm = fieldNameResolver.farmNameOf(userId, field).orElse(null);
            return OperationSearchResult.of(operationAssistant.listByFieldName(field.getIdentification(), userId).stream()
                    .filter(details -> sameName(details.fieldName(), field.getIdentification())
                            && (farm == null || sameName(details.farmName(), farm)))
                    .map(OperationDetailsToolResult::from).toList());
        });
    }

    /** "Plantio de 20/11/2026 às 08:00": o tipo, o dia e, se houver, a hora da operação. */
    private static String when(OperationAIPendingResponse operation) {
        String day = operation.date() == null ? "" : " de " + operation.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String hour = operation.time() == null ? "" : " às " + operation.time().format(DateTimeFormatter.ofPattern("HH:mm"));
        return operation.type() + day + hour;
    }

    private static boolean sameName(String a, String b) {
        return a != null && b != null && NameRefs.fold(a).equals(NameRefs.fold(b));
    }

    @Tool(description = "Lists all pending agricultural operations, overdue ones included (each one carries \"atrasada\" = true when its date has passed) (agenda, activities, to-do list) across all farms and fields of the authenticated user. Essential when the user asks for 'all operations', 'all scheduled activities', 'my agenda', or 'what needs to be done' without specifying a single field.")
    public List<OperationDetailsToolResult> listScheduledOperations(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        LocalDate today = LocalDate.now(clock);
        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_SCHEDULED_OPERATIONS,
                () -> operationAssistant.listScheduled(userId).stream()
                        .map(details -> OperationDetailsToolResult.from(details, today)).toList());
    }

    @Tool(description = "Proposes scheduling a new agricultural operation for a specific field by its name. Nothing is saved: the user must click Confirmar on the card shown in the chat. The agent MUST ask for specific fields depending on the type: For PLANTING, SPRAYING, FERTILIZING, LIMING, or OTHER, it MUST ask for 'productDescription' and 'dosage'. For HARVESTING (Colheita), it MUST ask for 'cropVariety', 'estimatedYield', 'grainMoisture', and 'destination'. Date (YYYY-MM-DD), time (HH:mm), area (ha), equipment, and operator are mandatory for ALL types. If the field name matches none or several, the options are shown to the user as buttons.")
    public String createOperationByFieldName(
            OperationByFieldNameCreationRequest request,
            ToolContext toolContext) {

        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.CREATE_OPERATION, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                if (request.area() == null) {
                    return call.fail("Informe a área do talhão em hectares.");
                }
                // 1. Resolve o talhão pelo nome
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, request.fieldName());
                if (!resolution.found()) {
                    return Choices.offerFields(toolCallEventBus, requestId, call, request.fieldName(),
                            resolution.candidates(), resolution.message(),
                            label -> scheduleOperationRequest(request, label));
                }
                Field field = resolution.field();

                // Separação de Validação por Tipo (Tratamento Diferenciado)
                if (OperationType.HARVESTING.equals(request.type())) {
                    if (request.cropVariety() == null || request.cropVariety().isBlank() ||
                            request.estimatedYield() == null ||
                            request.grainMoisture() == null ||
                            request.destination() == null || request.destination().isBlank()) {

                        return call.fail(
                                "Para agendar uma Colheita, preciso que informe: Cultura/Variedade, Estimativa (sc/ha), Umidade (%) e Destino/Armazenamento.");
                    }
                } else {
                    // Outras operações (Plantio, Pulverização, etc.) exigem Produto e Dosagem
                    if (request.productDescription() == null || request.productDescription().isBlank() ||
                            request.dosage() == null || request.dosage().isBlank()) {

                        return call.fail(
                                "Para realizar este agendamento, você deve informar o Produto/Descrição e a Dosagem utilizada.");
                    }
                }

                // 2. Resolve o ciclo ativo deste talhão
                Cycle activeCycle = activeCycleLookup.findActiveCycle(field.getId(), userId)
                        .orElseThrow(() -> new RuntimeException("Não foi possível encontrar um ciclo ativo para o talhão '"
                                + field.getIdentification() + "'. É necessário ter um ciclo ativo para registrar operações."));

                // 3. Prepara a requisição de domínio (agora analisando data e hora diretamente
                // do request)
                LocalDate opDate = LocalDate.parse(request.date());
                LocalTime opTime = LocalTime.parse(request.time());

                CreateOperationDomainRequest domainRequest = new CreateOperationDomainRequest(
                        field.getId(),
                        activeCycle.getId(),
                        request.type(),
                        opDate,
                        opTime,
                        request.area(),
                        request.equipment(),
                        request.operator(),
                        request.productDescription(),
                        request.dosage(),
                        request.cropVariety(),
                        request.estimatedYield(),
                        request.grainMoisture(),
                        request.destination(),
                        userId);

                // 4. Só PROPÕE: o talhão e a safra do resumo são os achados no sistema; grava no Confirmar.
                String when = whenOf(opDate, opTime);
                String link = operationsLink(field.getId());
                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.SCHEDULE,
                        scheduleSummary(request, field, activeCycle, when), link, () -> {
                            operationAssistant.createOperation(domainRequest);
                            return ActionResult.saved(String.format("Operação de %s agendada %s para %s.",
                                    request.type().getDescription(),
                                    NameRefs.named("no talhão", field.getIdentification()), when), link);
                        }));
                if (refused != null) {
                    return refused;
                }
                // A coleta do agendamento acaba aqui: o que falta é o clique, sem depender do texto do modelo.
                flowStateService.clearFlow(userId);
                return ToolReplies.awaitingConfirmation("agendamento de " + request.type().getDescription()
                        + " " + NameRefs.named("no talhão", field.getIdentification()));
            });
        } catch (Exception e) {
            log.error("Erro ao propor operação por nome de talhão: {}", e.getMessage());
            return UserFacingError.of("Erro ao agendar operação", e);
        }
    }

    private static List<String> scheduleSummary(OperationByFieldNameCreationRequest request, Field field,
            Cycle cycle, String when) {
        List<String> lines = new ArrayList<>();
        lines.add("Operação: " + request.type().getDescription());
        lines.add("Talhão: " + field.getIdentification());
        lines.add("Safra: " + cycle.getName());
        lines.add("Quando: " + when);
        lines.add("Área: " + Edits.decimal(request.area()) + " ha");
        lines.add("Equipamento: " + request.equipment());
        lines.add("Operador: " + request.operator());
        if (OperationType.HARVESTING.equals(request.type())) {
            lines.add("Variedade: " + request.cropVariety());
            lines.add("Estimativa: " + Edits.decimal(request.estimatedYield()) + " sc/ha");
            lines.add("Umidade: " + Edits.decimal(request.grainMoisture()) + " %");
            lines.add("Destino: " + request.destination());
        } else {
            lines.add("Produto: " + request.productDescription());
            lines.add("Dosagem: " + request.dosage());
        }
        return lines;
    }

    /** O pedido inteiro que o botão do talhão envia: leva o que a pessoa já informou; campo ausente não entra. */
    private static String scheduleOperationRequest(OperationByFieldNameCreationRequest request, String fieldLabel) {
        StringBuilder message = new StringBuilder("Agendar a operação");
        if (request.type() != null) {
            message.append(" de ").append(request.type().getDescription());
        }
        message.append(' ').append(Choices.ref("no talhão", fieldLabel));
        List<String> when = new ArrayList<>();
        Choices.addGiven(when, "em ", request.date());
        Choices.addGiven(when, "às ", request.time());
        when.forEach(part -> message.append(' ').append(part));
        List<String> given = new ArrayList<>();
        if (request.area() != null) {
            given.add(Edits.decimal(request.area()) + " ha");
        }
        Choices.addGiven(given, "equipamento ", request.equipment());
        Choices.addGiven(given, "operador ", request.operator());
        Choices.addGiven(given, "produto ", request.productDescription());
        Choices.addGiven(given, "dosagem ", request.dosage());
        Choices.addGiven(given, "variedade ", request.cropVariety());
        if (request.estimatedYield() != null) {
            given.add("estimativa " + Edits.decimal(request.estimatedYield()) + " sc/ha");
        }
        if (request.grainMoisture() != null) {
            given.add("umidade " + Edits.decimal(request.grainMoisture()) + "%");
        }
        Choices.addGiven(given, "destino ", request.destination());
        return given.isEmpty() ? message.toString() : message + ", com " + String.join(", ", given);
    }
}
