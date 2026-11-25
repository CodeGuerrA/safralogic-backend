package com.safralogic.backend.modules.field.domain.dto.response;

/**
 * Talhão ativo com a fazenda, o produtor e o dono, para quem monta resumo de fora do módulo (operação,
 * safra, visita) sem associação JPA entre os módulos. Só vem talhão cuja fazenda também está ativa.
 */
public record FieldContext(Long fieldId, String fieldName, Long farmId, String farmName, String city, String state,
        String producerName, String userId) {
}
