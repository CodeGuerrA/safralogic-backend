package com.safralogic.backend.modules.producer.domain.dto.response;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

/**
 * DTO de resposta para produtores.
 * Contém os dados básicos e o totalizador de fazendas.
 */
public record ProducerResponseDetails(
        String name,
        String email,
        String whatsapp,
        String document,
        DocumentType documentType,
        boolean active,
        Integer farmCount) {
}
