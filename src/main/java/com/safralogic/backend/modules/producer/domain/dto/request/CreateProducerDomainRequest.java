package com.safralogic.backend.modules.producer.domain.dto.request;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

/**
 * DOMAIN DTO: Representa os dados necessários para criar um produtor.
 * Java puro — zero dependências de frameworks.
 */
public record CreateProducerDomainRequest(
        String name,
        String email,
        String whatsapp,
        String document,
        DocumentType documentType,
        String userId) {
}
