package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldSummary;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class FieldTools {

    private final CreateFieldService createFieldService;
    private final ToolCallEventBus toolCallEventBus;
    private final FindFieldByFarmNameService findFieldByFarmNameService;

    @Tool(description = "Create a new field in the system.")
    public void createField(FieldCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createField\"}");

        try {
            createFieldService
                    .execute(new CreateFieldDomainRequest(request.farmId(), request.identification(), request.area(),
                            request.currentCrop(), request.soilType(), request.userId()));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createField\"}");
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createField\"}");
            throw e;
        }
    }

    @Tool(description = "List all registered fields for the authenticated user.")
    public List<FieldSummary> listFields(String farmName, String userId, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listFields\"}");

        try {
            List<FieldSummary> fields = findFieldByFarmNameService.execute(farmName, userId)
                    .stream()
                    .map(FieldSummary::from)
                    .toList();
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listFields\"}");
            return fields;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listFields\"}");
            throw e;
        }
    }

}
