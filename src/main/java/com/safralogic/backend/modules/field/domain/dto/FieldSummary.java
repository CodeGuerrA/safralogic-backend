package com.safralogic.backend.modules.field.domain.dto;

/** O talhão como quem o consulta de fora do módulo o enxerga: o id, a fazenda e a cultura atual, sem a entidade. */
public record FieldSummary(Long fieldId, Long farmId, String currentCrop) {
}
