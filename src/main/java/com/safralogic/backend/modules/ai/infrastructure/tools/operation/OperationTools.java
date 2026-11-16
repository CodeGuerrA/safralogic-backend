package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.OperationByFieldNameCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.OperationDetailsToolResult;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OperationTools {

    private final ToolCallEventBus toolCallEventBus;
    private final OperationModuleFacade operationFacade;
    private final FieldNameResolver fieldNameResolver;
    private final ActiveCycleFindPort cycleFindPort;

    @Tool(description = "Searches for pending/scheduled operations for a specific field by its name. Returns a list of pending operations with details like type, date, time and ID. The ID is for internal use by the AI and should NEVER be shown to the user.")
    public List<OperationAIPendingResponse> searchPendingOperationsByField(
            @ToolParam(description = "The name of the field to search for.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, "searchPendingOperationsByField",
                () -> operationFacade.listPendingByFieldName(fieldName, userId));
    }

    @Tool(description = "Updates the date and time of an existing operation. Use searchPendingOperationsByField first to get the correct operation ID if not sure. Date format: YYYY-MM-DD, Time format: HH:mm.")
    public String rescheduleOperation(
            RescheduleOperationRequest request,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, "rescheduleOperation", () -> {
                LocalDate date = LocalDate.parse(request.newDate());
                LocalTime time = LocalTime.parse(request.newTime());
                operationFacade.rescheduleOperation(request.operationId(), userId, date, time);

                return "Operação reagendada com sucesso para " + request.newDate() + " às " + request.newTime() + ".";
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao reagendar operação", e);
        }
    }

    // Ferramenta para meu agente listar as operações de um talhão pelo nome.
    @Tool(description = "Lists all agricultural operations (activities/history) for a specific field (talhão) given its identification name. This is essential when a user asks about the history, activities, or what has been done in a specific field. It returns comprehensive details including operation type, date, time, field identification, farm name, and location.")
    public List<OperationDetailsToolResult> listOperationsByFieldName(String fieldName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, "listOperationsByFieldName",
                () -> operationFacade.listByFieldName(fieldName, userId).stream()
                        .map(OperationDetailsToolResult::from).toList());
    }

    @Tool(description = "Lists all scheduled agricultural operations (agenda, activities, to-do list) across all farms and fields of the authenticated user. Essential when the user asks for 'all operations', 'all scheduled activities', 'my agenda', or 'what needs to be done' without specifying a single field.")
    public List<OperationDetailsToolResult> listScheduledOperations(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, "listScheduledOperations",
                () -> operationFacade.listScheduled(userId).stream()
                        .map(OperationDetailsToolResult::from).toList());
    }

    @Tool(description = "Schedules a new agricultural operation for a specific field by its name. The agent MUST ask for specific fields depending on the type: For PLANTING, SPRAYING, FERTILIZING, LIMING, or OTHER, it MUST ask for 'productDescription' and 'dosage'. For HARVESTING (Colheita), it MUST ask for 'cropVariety', 'estimatedYield', 'grainMoisture', and 'destination'. Date (YYYY-MM-DD), time (HH:mm), area (ha), equipment, and operator are mandatory for ALL types.")
    public String createOperationByFieldName(
            OperationByFieldNameCreationRequest request,
            ToolContext toolContext) {

        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, "createOperationByFieldName", call -> {
                // 1. Resolve o talhão pelo nome
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, request.fieldName());
                if (!resolution.found()) {
                    return call.fail(resolution.message());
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
                Cycle activeCycle = cycleFindPort.findActiveByFieldId(field.getId())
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

                // 4. Executa a criação da operação
                operationFacade.createOperation(domainRequest);

                return String.format("Operação de %s agendada com sucesso para o talhão %s no dia %s às %s.",
                        request.type().getDescription(), field.getIdentification(), request.date(), request.time());
            });
        } catch (Exception e) {
            log.error("Erro ao criar operação por nome de talhão: {}", e.getMessage());
            return UserFacingError.of("Erro ao agendar operação", e);
        }
    }
}
