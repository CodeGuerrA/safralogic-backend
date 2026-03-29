package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

public record ProducerSummary(
                String name,
                String documentType,
                String maskedDocument,
                String email,
                String whatsapp,
                Integer farmCount) {
}
