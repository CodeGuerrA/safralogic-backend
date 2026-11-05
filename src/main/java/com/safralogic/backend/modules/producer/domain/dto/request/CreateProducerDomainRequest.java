package com.safralogic.backend.modules.producer.domain.dto.request;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import java.util.UUID;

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
        String userId,
        UUID clientRequestId) {

    /** Criação sem identificador de envio (cliente web). */
    public CreateProducerDomainRequest(String name, String email, String whatsapp, String document,
            DocumentType documentType, String userId) {
        this(name, email, whatsapp, document, documentType, userId, null);
    }
}
