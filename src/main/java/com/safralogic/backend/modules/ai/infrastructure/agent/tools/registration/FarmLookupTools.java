package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.application.facade.FarmDetailsLister;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;

import lombok.RequiredArgsConstructor;

/**
 * A consulta das fazendas, só leitura. Fica fora do {@link FarmTools} (que propõe cadastro e edição) porque Fazendas
 * e Talhões a recebem: "minhas fazendas e os meus talhões" se responde num especialista só, sem repasse.
 */
@Component
@RequiredArgsConstructor
public class FarmLookupTools {

    private final FarmDetailsLister farmDetailsLister;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Lists all active farms (fazendas) associated with the authenticated user. This is helpful when you need to know which farms are available for the current user to perform other actions like creating fields or operations. Returns a list with farm details including name, location, and field count.")
    public List<FarmResponseDetails> getFarms(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.GET_FARMS,
                () -> farmDetailsLister.listFarmDetails(userId));
    }
}
