package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

public record ProducerCreationRequest(
        String name,
        String email,
        String whatsapp,
        String document,
        DocumentType documentType,
        String userId) {

}
