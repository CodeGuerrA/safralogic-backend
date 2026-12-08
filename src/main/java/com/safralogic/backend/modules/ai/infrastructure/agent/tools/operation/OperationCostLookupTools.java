package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;


import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationWithoutCostToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationsWithoutCostToolResult;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationWithoutCostLister;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Quais operações da safra em andamento ainda estão sem custo: é de onde a IA tira o id para lançar o custo de uma
 * operação já concluída. Só leitura; as fachadas conferem o dono do talhão e do ciclo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationCostLookupTools {

    private static final int PAGE_SIZE = 20;

    private final ToolCallEventBus toolCallEventBus;
    private final OperationWithoutCostLister operations;
    private final FieldNameResolver fieldNameResolver;
    private final ActiveCycleLookup activeCycleLookup;

    @Tool(description = """
            Lists the operations of the field's season in progress that have no cost yet (pending or done; operations
            whose inputs already came from stock are left out), most recent first, up to 20. Read-only.
            Use it to find the operation ID before registerOperationCost, or when the user asks which operations are
            missing a cost: "o que falta lançar de custo no Talhão Norte?". The IDs are internal: never show them.
            Pass the field name (omit it when the user did not say; the tool shows the fields as buttons).
            """)
    public OperationsWithoutCostToolResult listOperationsWithoutCost(
            @ToolParam(required = false, description = "The name (identification) of the field. Omit when the user did not say.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_OPERATIONS_WITHOUT_COST, call -> {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
            if (!resolution.found()) {
                Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                        resolution.message(), label -> "Quais operações " + Choices.ref("do talhão", label)
                                + " estão sem custo?");
                return new OperationsWithoutCostToolResult(resolution.candidates().isEmpty() ? resolution.message()
                        : "Qual talhão você quer? Escolha uma das opções.", List.of());
            }
            Field field = resolution.field();
            // A fachada do ciclo confere o dono do talhão; a de operações, o dono do ciclo.
            Cycle cycle = activeCycleLookup.findActiveCycle(field.getId(), userId).orElse(null);
            if (cycle == null) {
                return new OperationsWithoutCostToolResult(
                        NameRefs.named("O talhão", field.getIdentification())
                                + " não tem safra em andamento.", List.of());
            }
            List<OperationWithoutCostToolResult> found = operations
                    .listWithoutCostByCycle(cycle.getId(), PageRequest.of(0, PAGE_SIZE), userId).stream()
                    .map(op -> new OperationWithoutCostToolResult(op.getId(), op.getType().getDescription(),
                            op.getDate(), op.getStatus().getDescription()))
                    .toList();
            return new OperationsWithoutCostToolResult(found.isEmpty() ? "Todas as operações dessa safra já têm custo." : null,
                    found);
        });
    }
}
