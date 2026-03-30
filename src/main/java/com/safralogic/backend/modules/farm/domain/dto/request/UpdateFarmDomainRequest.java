package com.safralogic.backend.modules.farm.domain.dto.request;

/**
 * DOMAIN DTO: Representa os dados necessários para atualizar uma fazenda.
 * Java puro — zero dependências de frameworks.
 */
public record UpdateFarmDomainRequest(
                Long id,
                String name,
                String city,
                String state,
                String userId) {
}
