package com.safralogic.backend.modules.cycle.domain.dto;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** A safra com o resultado econômico dela. */
public record CycleSeasonResult(Cycle cycle, SeasonResult result) {
}
