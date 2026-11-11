package com.safralogic.backend.modules.ai.infrastructure.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.SearchFarmByNameService;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class FieldTools {

    private final CreateFieldService createFieldService;
    private final ToolCallEventBus toolCallEventBus;
    private final FlowStateService flowStateService;
    private final FindFieldByFarmNameService findFieldByFarmNameService;
    private final SearchFarmByNameService searchFarmByNameService;

    // Ferramenta para meu fazer o cadastro de um talhao.
    @Tool(description = "Useful for creating a new field (talhão) within a specific farm. It requires the farm name, identification (the name of the field), area (in hectares), current crop (e.g., Soy, Corn) and soil type. The farm is automatically looked up by name; if multiple farms with the same name exist, an error will guide the user to be more specific.")
    public String createField(FieldCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createField\"}");

        try {
            List<Farm> farms = searchFarmByNameService.execute(request.farmName(), userId);

            if (farms.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createField\"}");
                return "Erro: Fazenda '" + request.farmName() + "' não encontrada.";
            }

            if (farms.size() > 1) {
                String names = String.join(", ", farms.stream().map(Farm::getName).toList());
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createField\"}");
                return "Erro: Múltiplas fazendas encontradas com o nome '" + request.farmName() + "' (" + names
                        + "). Por favor, seja mais específico.";
            }

            Farm farm = farms.get(0);
            createFieldService.execute(new CreateFieldDomainRequest(farm.getId(), request.identification(),
                    request.area(), request.currentCrop(), request.soilType(), userId));
            // O cadastro terminou de verdade: o fluxo de conversa acaba aqui, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createField\"}");
            return "Talhão '" + request.identification() + "' criado com sucesso na fazenda " + farm.getName() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createField\"}");
            throw e;
        }
    }

    // Ferramenta para meu agente listar os talhoes de uma fazenda.
    @Tool(description = "Lists all registered fields (talhões) for a specific farm of the authenticated user. This is essential for knowing which fields exist in a farm before performing operations like adding a soil analysis or recording an operation. Requires the farm name. Returns a list of field details including identification, area, and current crop.")
    public List<FieldResponseDetails> listFields(String farmName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listFields\"}");

        try {
            List<FieldResponseDetails> fields = findFieldByFarmNameService.execute(farmName, userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listFields\"}");
            return fields;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listFields\"}");
            throw e;
        }
    }

}
