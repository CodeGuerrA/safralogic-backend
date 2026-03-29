package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.OperationData;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.FindFarmService;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OperationTools {

    private final OperationListPort operationListPort;
    private final FindFieldService findFieldService;
    private final FindFarmService findFarmService;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = """
            Returns all operations for the current month, enriched with field and farm names.
            The response is a structured list — the AI agent is responsible for grouping and formatting.
            Use when the user asks about scheduled, pending, or registered operations for this month.
            """)
    public List<OperationData> listOperationsThisMonth(String userId, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listOperationsThisMonth\"}");

        try {
            YearMonth now = YearMonth.now();
            List<Operation> operations = operationListPort.listByUserIdAndMonth(
                    userId, now.getMonthValue(), now.getYear());

            Map<Long, Field> fieldCache = new LinkedHashMap<>();
            Map<Long, Farm> farmCache = new LinkedHashMap<>();

            for (Operation op : operations) {
                if (fieldCache.containsKey(op.getFieldId())) continue;
                try {
                    Field field = findFieldService.execute(op.getFieldId(), userId);
                    fieldCache.put(op.getFieldId(), field);
                    if (!farmCache.containsKey(field.getFarmId())) {
                        Farm farm = findFarmService.execute(field.getFarmId(), userId);
                        farmCache.put(field.getFarmId(), farm);
                    }
                } catch (Exception e) {
                    log.warn("Skipping operation {}: field/farm not found for userId={}", op.getId(), userId);
                }
            }

            List<OperationData> result = new ArrayList<>();
            for (Operation op : operations) {
                Field field = fieldCache.get(op.getFieldId());
                if (field == null) continue;
                Farm farm = farmCache.get(field.getFarmId());
                if (farm == null) continue;

                result.add(new OperationData(
                        op.getId(),
                        op.getType().getDescription(),
                        op.getDate().toString(),
                        op.getTime().toString(),
                        op.getFieldId(),
                        field.getIdentification(),
                        farm.getName(),
                        farm.getCity(),
                        farm.getState()));
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listOperationsThisMonth\"}");
            return result;

        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listOperationsThisMonth\"}");
            throw e;
        }
    }
}
