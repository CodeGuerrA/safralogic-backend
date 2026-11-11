package com.safralogic.backend.modules.ai.infrastructure.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FarmTools {

    private final CreateFarmService createFarmService;
    private final SearchProducerService searchProducerService;
    private final ToolCallEventBus toolCallEventBus;
    private final FlowStateService flowStateService;
    private final FindFarmsByUserIdService findFarmsByUserIdService;

    // Ferramenta para meu agente fazer o cadastro de uma fazenda.
    @Tool(description = "Useful for creating a new farm (fazenda) for a specific producer. It requires the farm name, city, state and producer name. The producer is automatically looked up by name; if the name is ambiguous or not found, an error message will guide the user.")
    public String createFarm(FarmCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}");

        try {
            List<Producer> producers = searchProducerService.execute(userId, request.producerName());

            if (producers.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
                return "Erro: Produtor '" + request.producerName() + "' não encontrado.";
            }

            if (producers.size() > 1) {
                String names = String.join(", ", producers.stream().map(Producer::getName).toList());
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
                return "Erro: Múltiplos produtores encontrados com o nome '" + request.producerName() + "' (" + names
                        + "). Por favor, seja mais específico.";
            }

            Long producerId = producers.get(0).getId();
            createFarmService.execute(new CreateFarmDomainRequest(request.farmName(), request.city(), request.state(),
                    producerId, userId));
            // O cadastro terminou de verdade: o fluxo de conversa acaba aqui, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}");
            return "Fazenda '" + request.farmName() + "' criada com sucesso para o produtor "
                    + producers.get(0).getName() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
            throw e;
        }
    }

    // Ferramenta para listar fazendas do usuário
    @Tool(description = "Lists all active farms (fazendas) associated with the authenticated user. This is helpful when you need to know which farms are available for the current user to perform other actions like creating fields or operations. Returns a list with farm details including name, location, and field count.")
    public List<FarmResponseDetails> getFarms(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"getFarms\"}");

        try {
            List<FarmResponseDetails> farms = findFarmsByUserIdService.execute(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"getFarms\"}");
            return farms;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"getFarms\"}");
            throw e;
        }
    }
}
