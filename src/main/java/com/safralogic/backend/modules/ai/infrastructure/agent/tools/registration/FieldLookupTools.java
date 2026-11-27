package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.field.application.facade.FieldDetailsLister;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;

import lombok.RequiredArgsConstructor;

/**
 * A consulta dos talhões de uma fazenda, só leitura. Fica fora do {@link FieldTools} (que propõe cadastro e edição)
 * porque Fazendas e Talhões a recebem.
 */
@Component
@RequiredArgsConstructor
public class FieldLookupTools {

    private final FieldDetailsLister fieldDetailsLister;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Lists all registered fields (talhões) for a specific farm of the authenticated user. This is essential for knowing which fields exist in a farm before performing operations like adding a soil analysis or recording an operation. Requires the farm name. Returns a list of field details including identification, area, and current crop.")
    public List<FieldResponseDetails> listFields(String farmName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_FIELDS,
                () -> fieldDetailsLister.listFieldDetailsByFarmName(farmName, userId));
    }
}
