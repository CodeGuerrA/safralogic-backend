package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

public record ProducerSummary(
        String name,
        String documentType,
        String maskedDocument,
        String email,
        String whatsapp,
        Integer farmCount) {

    public static ProducerSummary from(Producer producer) {
        String masked = producer.getDocumentType() == DocumentType.CNPJ
                ? "**.***.***/***/****-**"
                : "***.***.***-**";

        return new ProducerSummary(
                producer.getName(),
                producer.getDocumentType().name(),
                masked,
                producer.getEmail(),
                producer.getWhatsapp(),
                producer.getFarmCount());
    }
}
