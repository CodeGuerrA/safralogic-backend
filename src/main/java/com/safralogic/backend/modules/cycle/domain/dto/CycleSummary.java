package com.safralogic.backend.modules.cycle.domain.dto;

import java.time.LocalDate;

/** A safra na listagem do talhão, como quem a consulta de fora do módulo a enxerga: o id e o início, sem a entidade. */
public record CycleSummary(Long cycleId, LocalDate startDate) {
}
