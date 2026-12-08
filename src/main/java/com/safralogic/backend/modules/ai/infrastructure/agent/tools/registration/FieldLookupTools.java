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
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.field.application.facade.FieldDetailsLister;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
import com.safralogic.backend.modules.field.domain.entity.Field;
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
    private final FarmNameResolver farmNameResolver;
    private final FieldLister fieldLister;
    private final FieldNameResolver fieldNameResolver;

    @Tool(description = "Lists all registered fields (talhões) for a specific farm of the authenticated user. This is essential for knowing which fields exist in a farm before performing operations like adding a soil analysis or recording an operation. Requires the farm name. Returns a list of field details including identification, area, and current crop.")
    public List<FieldResponseDetails> listFields(String farmName,
            @ToolParam(required = false, description = "true only when the person asked to SEE the fields (\"me mostre os talhões\", \"quais talhões a fazenda tem\"): the fields then also appear as buttons that open each field's menu. Omit when you only need the list to do something else.") Boolean asButtons,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_FIELDS, () -> {
            List<FieldResponseDetails> fields = fieldDetailsLister.listFieldDetailsByFarmName(farmName, userId);
            if (Boolean.TRUE.equals(asButtons)) {
                offerFields(requestId, userId, farmName);
            }
            return fields;
        });
    }

    /**
     * Cada talhão da fazenda vira um botão que abre o menu dele ({@link FieldMenuTools}). O rótulo é o que o resolvedor de talhão aceita de
     * volta ("Talhão 1, fazenda Esperança" quando o nome se repete), então o clique acha exatamente aquele talhão.
     */
    private void offerFields(String requestId, String userId, String farmName) {
        FarmNameResolver.Resolution farm = farmNameResolver.resolve(userId, farmName);
        if (!farm.found()) {
            return;
        }
        Long farmId = farm.farm().getId();
        List<Field> ofFarm = fieldLister.listFields(userId).stream()
                .filter(field -> farmId.equals(field.getFarmId())).limit(Choices.MAX_SUGGESTIONS).toList();
        if (ofFarm.isEmpty()) {
            return;
        }
        toolCallEventBus.emitChoices(requestId, ofFarm.stream().map(field -> {
            String label = fieldNameResolver.labelOf(userId, field);
            return new Choice(NameRefs.withoutPosition(label),
                    Choices.normalized("O que posso ver " + Choices.ref("no talhão", label) + "?"));
        }).toList());
    }
}
