package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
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
    private final FarmNameResolver farmNameResolver;

    @Tool(description = "Lists all active farms (fazendas) associated with the authenticated user. This is helpful when you need to know which farms are available for the current user to perform other actions like creating fields or operations. Returns a list with farm details including name, location, and field count.")
    public List<FarmResponseDetails> getFarms(
            @ToolParam(required = false, description = "true only when the person asked to SEE their farms (\"me mostre as fazendas\", \"quais são minhas fazendas\"): the farms then also appear as buttons that open each farm's menu. Omit when you only need the list to do something else.") Boolean asButtons,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.GET_FARMS, () -> {
            List<FarmResponseDetails> farms = farmDetailsLister.listFarmDetails(userId);
            if (Boolean.TRUE.equals(asButtons)) {
                offerFarmMenus(requestId, userId);
            }
            return farms;
        });
    }

    /**
     * Cada fazenda vira um botão que abre o menu dela, com o mesmo pedido do menu da fazenda. O rótulo é o que o
     * resolvedor aceita de volta: duas "Esperança" levam o produtor.
     */
    private void offerFarmMenus(String requestId, String userId) {
        FarmNameResolver.Resolution all = farmNameResolver.resolve(userId, null);
        List<String> labels = all.found() ? List.of(all.farm().getName().strip()) : all.candidates();
        if (labels.isEmpty()) {
            return;
        }
        toolCallEventBus.emitChoices(requestId, labels.stream()
                .map(label -> new Choice(label, Choices.normalized(
                        "O que posso ver " + Choices.ref("na fazenda", label) + "?")))
                .toList());
    }
}
