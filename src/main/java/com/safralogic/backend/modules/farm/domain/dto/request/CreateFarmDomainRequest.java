package com.safralogic.backend.modules.farm.domain.dto.request;

import java.util.UUID;

/**
 * DOMAIN DTO: Representa os dados necessários para criar uma fazenda.
 * Java puro — zero dependências de frameworks.
 */
public record CreateFarmDomainRequest(
                String name,
                String city,
                String state,
                Long producerId,
                String userId,
                UUID clientRequestId) {

        /** Criação sem identificador de envio (cliente web). */
        public CreateFarmDomainRequest(String name, String city, String state, Long producerId, String userId) {
                this(name, city, state, producerId, userId, null);
        }
}
