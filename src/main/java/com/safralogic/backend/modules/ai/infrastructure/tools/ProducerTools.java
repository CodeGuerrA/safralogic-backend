package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProducerTools {

    private final CreateProducerService createProducerService;

    @Tool(description = "Create a new producer in the system. documentType must be CPF or CNPJ.")
    public String createProducer(String name, String email, String whatsapp, String document, String documentType,
            String userId) {
        DocumentType type = DocumentType.valueOf(documentType.toUpperCase());
        createProducerService.execute(new CreateProducerDomainRequest(name, email, whatsapp, document, type, userId));
        return "Produtor criado com sucesso.";
    }

}
