package com.safralogic.backend.modules.farm.domain.dto.request;

/**
 * DOMAIN DTO: Dados necessários para atualizar a localização de uma fazenda.
 * Java puro — zero dependências de frameworks.
 */
public record UpdateFarmLocationDomainRequest(
                Long id,
                Double latitude,
                Double longitude,
                String userId) {
}
