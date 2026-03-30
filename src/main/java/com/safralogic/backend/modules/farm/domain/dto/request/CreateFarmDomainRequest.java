package com.safralogic.backend.modules.farm.domain.dto.request;

/**
 * DOMAIN DTO: Representa os dados necessários para criar uma fazenda.
 * Java puro — zero dependências de frameworks.
 */
public record CreateFarmDomainRequest(
                String name,
                String city,
                String state,
                Long producerId,
                String userId) {
}
