package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.shared.util.SecurityUtils;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProducerTools {

    private final CreateProducerService createProducerService;

    @Tool(description = "Create a new producer in the system. documentType must be CPF or CNPJ.")
    public String createProducer(String name, String document, String documentType, String email, String whatsapp) {
        String userId = SecurityUtils.getCurrentUserId();

        CreateProducerDomainRequest request = new CreateProducerDomainRequest(
                name, email, whatsapp, document, DocumentType.valueOf(documentType.toUpperCase()), userId);

        Producer saved = createProducerService.execute(request);
        return "Produtor criado com sucesso. ID: " + saved.getId() + ", Nome: " + saved.getName();
    }

}
