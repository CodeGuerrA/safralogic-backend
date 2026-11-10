package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.OperationByFieldNameCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.service.*;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OperationTools {

    private final ToolCallEventBus toolCallEventBus;
    private final FindOperationsByFieldNameService findOperationsByFieldNameService;
    private final ListScheduledOperationsService listScheduledOperationsService;
    private final CreateOperationService createOperationService;
    private final FieldNameResolver fieldNameResolver;
    private final CycleFindPort cycleFindPort;
    private final FindPendingOperationsByFieldNameService findPendingOperationsByFieldNameService;
    private final RescheduleOperationService rescheduleService;

    @Tool(description = "Searches for pending/scheduled operations for a specific field by its name. Returns a list of pending operations with details like type, date, time and ID. The ID is for internal use by the AI and should NEVER be shown to the user.")
    public List<OperationAIPendingResponse> searchPendingOperationsByField(
            @ToolParam(description = "The name of the field to search for.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchPendingOperationsByField\"}");

        try {
            List<OperationAIPendingResponse> results = findPendingOperationsByFieldNameService.execute(fieldName,
                    userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPendingOperationsByField\"}");
            return results;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchPendingOperationsByField\"}");
            throw e;
        }
    }

    @Tool(description = "Updates the date and time of an existing operation. Use searchPendingOperationsByField first to get the correct operation ID if not sure. Date format: YYYY-MM-DD, Time format: HH:mm.")
    public String rescheduleOperation(
            RescheduleOperationRequest request,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"rescheduleOperation\"}");

        try {
            LocalDate date = LocalDate.parse(request.newDate());
            LocalTime time = LocalTime.parse(request.newTime());
            rescheduleService.execute(userId, request.operationId(), date, time);

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"rescheduleOperation\"}");
            return "Operação reagendada com sucesso para " + request.newDate() + " às " + request.newTime() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"rescheduleOperation\"}");
            return "Erro ao reagendar operação: " + e.getMessage();
        }
    }

    // Ferramenta para meu agente listar as operações de um talhão pelo nome.
    @Tool(description = "Lists all agricultural operations (activities/history) for a specific field (talhão) given its identification name. This is essential when a user asks about the history, activities, or what has been done in a specific field. It returns comprehensive details including operation type, date, time, field identification, farm name, and location.")
    public List<OperationResponseDetails> listOperationsByFieldName(String fieldName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listOperationsByFieldName\"}");

        try {
            List<OperationResponseDetails> operations = findOperationsByFieldNameService.execute(fieldName, userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listOperationsByFieldName\"}");
            return operations;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listOperationsByFieldName\"}");
            throw e;
        }
    }

    @Tool(description = "Lists all scheduled agricultural operations (agenda, activities, to-do list) across all farms and fields of the authenticated user. Essential when the user asks for 'all operations', 'all scheduled activities', 'my agenda', or 'what needs to be done' without specifying a single field.")
    public List<OperationResponseDetails> listScheduledOperations(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listScheduledOperations\"}");

        try {
            List<OperationResponseDetails> operations = listScheduledOperationsService.execute(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listScheduledOperations\"}");
            return operations;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listScheduledOperations\"}");
            throw e;
        }
    }

    @Tool(description = "Schedules a new agricultural operation for a specific field by its name. The agent MUST ask for specific fields depending on the type: For PLANTING, SPRAYING, FERTILIZING, LIMING, or OTHER, it MUST ask for 'productDescription' and 'dosage'. For HARVESTING (Colheita), it MUST ask for 'cropVariety', 'estimatedYield', 'grainMoisture', and 'destination'. Date (YYYY-MM-DD), time (HH:mm), area (ha), equipment, and operator are mandatory for ALL types.")
    public String createOperationByFieldName(
            OperationByFieldNameCreationRequest request,
            ToolContext toolContext) {

        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createOperationByFieldName\"}");

        try {
            // 1. Resolve o talhão pelo nome
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, request.fieldName());
            if (!resolution.found()) {
                toolCallEventBus.emit(requestId,
                        "{\"event\":\"tool_error\",\"tool\":\"createOperationByFieldName\"}");
                return resolution.message();
            }
            Field field = resolution.field();

            // Separação de Validação por Tipo (Tratamento Diferenciado)
            if (OperationType.HARVESTING.equals(request.type())) {
                if (request.cropVariety() == null || request.cropVariety().isBlank() ||
                        request.estimatedYield() == null ||
                        request.grainMoisture() == null ||
                        request.destination() == null || request.destination().isBlank()) {

                    String errorMsg = "Para agendar uma Colheita, preciso que informe: Cultura/Variedade, Estimativa (sc/ha), Umidade (%) e Destino/Armazenamento.";
                    toolCallEventBus.emit(requestId,
                            "{\"event\":\"tool_error\",\"tool\":\"createOperationByFieldName\"}");
                    return errorMsg;
                }
            } else {
                // Outras operações (Plantio, Pulverização, etc.) exigem Produto e Dosagem
                if (request.productDescription() == null || request.productDescription().isBlank() ||
                        request.dosage() == null || request.dosage().isBlank()) {

                    String errorMsg = "Para realizar este agendamento, você deve informar o Produto/Descrição e a Dosagem utilizada.";
                    toolCallEventBus.emit(requestId,
                            "{\"event\":\"tool_error\",\"tool\":\"createOperationByFieldName\"}");
                    return errorMsg;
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
            createOperationService.execute(domainRequest);

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createOperationByFieldName\"}");

            return String.format("Operação de %s agendada com sucesso para o talhão %s no dia %s às %s.",
                    request.type().getDescription(), field.getIdentification(), request.date(), request.time());

        } catch (Exception e) {
            log.error("Erro ao criar operação por nome de talhão: {}", e.getMessage());
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createOperationByFieldName\"}");
            return "Erro ao agendar operação: " + e.getMessage();
        }
    }
}
