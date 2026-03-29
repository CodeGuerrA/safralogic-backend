package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldSummary;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.SearchFarmByNameService;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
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
    private final SearchFarmByNameService searchFarmByNameService;

    // Ferramenta para meu fazer o cadastro de um talhao.
    @Tool(description = "Create a new field/talhão in the system. The farm is looked up by name.")
    public String createField(FieldCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createField\"}");

        try {
            List<Farm> farms = searchFarmByNameService.execute(request.farmName(), request.userId());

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
                    request.area(), request.currentCrop(), request.soilType(), request.userId()));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createField\"}");
            return "Talhão '" + request.identification() + "' criado com sucesso na fazenda " + farm.getName() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createField\"}");
            throw e;
        }
    }

    // Ferramenta para meu agente listar os talhoes de uma fazenda.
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
