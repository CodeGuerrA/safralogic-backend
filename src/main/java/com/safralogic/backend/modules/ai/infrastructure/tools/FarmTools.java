package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FarmTools {

    private final CreateFarmService createFarmService;
    private final SearchProducerService searchProducerService;
    private final ToolCallEventBus toolCallEventBus;

    // Ferramenta para meu agente fazer o cadastro de uma fazenda.
    @Tool(description = "Create a new farm. The producer is looked up by name.")
    public String createFarm(FarmCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}");

        try {
            List<Producer> producers = searchProducerService.execute(request.userId(), request.producerName());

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
                    producerId, request.userId()));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}");
            return "Fazenda '" + request.farmName() + "' criada com sucesso para o produtor "
                    + producers.get(0).getName() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
            throw e;
        }
    }
}
