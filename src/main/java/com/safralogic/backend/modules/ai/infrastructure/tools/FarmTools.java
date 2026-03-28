package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.domain.dto.CreateFarmDomainRequest;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FarmTools {

    private final CreateFarmService createFarmService;
    private final SearchProducerService searchProducerService;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Cria uma nova fazenda. O produtor deve ser buscado pelo nome.")
    public String createFarm(String farmName, String city, String state, String producerName, String userId,
            ToolContext toolContext) {
        String requestId = extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}");

        try {
            List<Producer> producers = searchProducerService.execute(userId, producerName);

            if (producers.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
                return "Erro: Produtor '" + producerName + "' não encontrado.";
            }

            if (producers.size() > 1) {
                String names = String.join(", ", producers.stream().map(Producer::getName).toList());
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
                return "Erro: Múltiplos produtores encontrados com o nome '" + producerName + "' (" + names
                        + "). Por favor, seja mais específico.";
            }

            Long producerId = producers.get(0).getId();
            createFarmService.execute(new CreateFarmDomainRequest(farmName, city, state, producerId, userId));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}");
            return "Fazenda '" + farmName + "' criada com sucesso para o produtor " + producers.get(0).getName() + ".";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}");
            throw e;
        }
    }

    private String extractRequestId(ToolContext toolContext) {
        if (toolContext == null) return null;
        Object id = toolContext.getContext().get("requestId");
        return id instanceof String s ? s : null;
    }
}
