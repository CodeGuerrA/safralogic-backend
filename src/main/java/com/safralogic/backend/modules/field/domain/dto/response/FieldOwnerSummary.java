package com.safralogic.backend.modules.field.domain.dto.response;

/**
 * Talhão com a fazenda e o dono, para rotina do sistema que parte de uma lista de ids de talhão (alertas
 * de laudo). Só traz talhão e fazenda ativos.
 */
public record FieldOwnerSummary(Long fieldId, String fieldName, Long farmId, String farmName, String userId) {
}
