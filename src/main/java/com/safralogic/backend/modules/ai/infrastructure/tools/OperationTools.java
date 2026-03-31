package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.operation.application.service.FindOperationsByFieldNameService;
import com.safralogic.backend.modules.operation.application.service.ListScheduledOperationsService;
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
}
