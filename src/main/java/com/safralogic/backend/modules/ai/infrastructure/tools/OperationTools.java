package com.safralogic.backend.modules.ai.infrastructure.tools;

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
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.service.*;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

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
    private final FieldFindPort fieldFindPort;
    private final CycleFindPort cycleFindPort;
    private final FindPendingOperationsByFieldNameService findPendingOperationsByFieldNameService;
    private final RescheduleOperationService rescheduleService;

    @Tool(description = "Searches for pending/scheduled operations for a specific field by its name. Returns a list of pending operations with details like type, date, time and ID. The ID is for internal use by the AI and should NEVER be shown to the user.")
    public List<OperationAIPendingResponse> searchPendingOperationsByField(
            @ToolParam(description = "The name of the field to search for.") String fieldName,
            @ToolParam(description = "The authenticated user ID.") String userId,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchPendingOperationsByField\"}");

        if (userId == null || userId.isBlank()) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPendingOperationsByField\"}");
            return List.of();
        }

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
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"rescheduleOperation\"}");

        try {
            LocalDate date = LocalDate.parse(request.newDate());
            LocalTime time = LocalTime.parse(request.newTime());
            rescheduleService.execute(request.userId(), request.operationId(), date, time);

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"rescheduleOperation\"}");
            return "Operação reagendada com sucesso para " + request.newDate() + " às " + request.newTime() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"rescheduleOperation\"}");
            return "Erro ao reagendar operação: " + e.getMessage();
        }
    }

    // Ferramenta para meu agente listar as operações de um talhão pelo nome.
    @Tool(description = "Lists all agricultural operations (activities/history) for a specific field (talhão) given its identification name and the userId. This is essential when a user asks about the history, activities, or what has been done in a specific field. It returns comprehensive details including operation type, date, time, field identification, farm name, and location.")
    public List<OperationResponseDetails> listOperationsByFieldName(String fieldName, String userId,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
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

    @Tool(description = "Lists all scheduled agricultural operations for a given userId. This is useful when the user wants to see their next activities or a general agenda across all fields and farms.")
    public List<OperationResponseDetails> listScheduledOperationsByUserId(String userId,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listScheduledOperationsByUserId\"}");

        try {
            List<OperationResponseDetails> operations = listScheduledOperationsService.execute(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listScheduledOperationsByUserId\"}");
            return operations;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listScheduledOperationsByUserId\"}");
            throw e;
        }
    }

    @Tool(description = "Schedules a new agricultural operation for a specific field by its name. The agent MUST extract all details from the user's message, including the operation type, the field name (talhão), the equipment used, and the operator's name (if mentioned). The field ID and current cycle will be resolved automatically. Useful for record keeping of planting, spraying, fertilizing, harvesting, and liming.")
    public String createOperationByFieldName(
            OperationByFieldNameCreationRequest request,
            ToolContext toolContext) {

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createOperationByFieldName\"}");

        try {
            // 1. Resolve o talhão pelo nome
            Field field = fieldFindPort.findFieldByIdentification(request.userId(), request.fieldName())
                    .orElseThrow(() -> new RuntimeException("Talhão '" + request.fieldName() + "' não encontrado."));

            // 2. Resolve o ciclo ativo deste talhão
            Cycle activeCycle = cycleFindPort.findActiveByFieldId(field.getId())
                    .orElseThrow(() -> new RuntimeException("Não foi possível encontrar um ciclo ativo para o talhão '"
                            + request.fieldName() + "'. É necessário ter um ciclo ativo para registrar operações."));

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
                    request.userId());

            // 4. Executa a criação da operação
            createOperationService.execute(domainRequest);

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createOperationByFieldName\"}");

            return String.format("Operação de %s agendada com sucesso para o talhão %s no dia %s às %s.",
                    request.type().getDescription(), request.fieldName(), request.date(), request.time());

        } catch (Exception e) {
            log.error("Erro ao criar operação por nome de talhão: {}", e.getMessage());
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createOperationByFieldName\"}");
            return "Erro ao agendar operação: " + e.getMessage();
        }
    }
}
