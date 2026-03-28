package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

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

    @Tool(description = "Cria uma nova fazenda. O produtor deve ser buscado pelo nome.")
    public String createFarm(String farmName, String city, String state, String producerName, String userId) {
        List<Producer> producers = searchProducerService.execute(userId, producerName);

        if (producers.isEmpty()) {
            return "Erro: Produtor '" + producerName + "' não encontrado.";
        }

        if (producers.size() > 1) {
            String names = String.join(", ", producers.stream().map(Producer::getName).toList());
            return "Erro: Múltiplos produtores encontrados com o nome '" + producerName + "' (" + names
                    + "). Por favor, seja mais específico.";
        }

        Long producerId = producers.get(0).getId();
        createFarmService.execute(new CreateFarmDomainRequest(farmName, city, state, producerId, userId));
        return "Fazenda '" + farmName + "' criada com sucesso para o produtor " + producers.get(0).getName() + ".";
    }
}
