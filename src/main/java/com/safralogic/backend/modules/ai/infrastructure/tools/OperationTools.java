package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.operation.application.dto.OperationDetails;
import com.safralogic.backend.modules.operation.application.service.FindOperationsByFieldNameService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OperationTools {

    private final ToolCallEventBus toolCallEventBus;
    private final FindOperationsByFieldNameService findOperationsByFieldNameService;

    // Ferramenta para meu agente listar as operações do mês atual.

    @Tool(description = "List all operations for a specific field name.")
    public List<OperationDetails> listOperationsByFieldName(String fieldName, String userId, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listOperationsByFieldName\"}");

        try {
            List<OperationDetails> operations = findOperationsByFieldNameService.execute(fieldName, userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listOperationsByFieldName\"}");
            return operations;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listOperationsByFieldName\"}");
            throw e;
        }
    }
}
