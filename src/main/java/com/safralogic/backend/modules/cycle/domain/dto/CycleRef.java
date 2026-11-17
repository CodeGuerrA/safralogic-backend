package com.safralogic.backend.modules.cycle.domain.dto;

/** A safra como quem a consulta de fora do módulo a enxerga: o id e o talhão a que pertence, sem a entidade. */
public record CycleRef(Long cycleId, Long fieldId) {
}
