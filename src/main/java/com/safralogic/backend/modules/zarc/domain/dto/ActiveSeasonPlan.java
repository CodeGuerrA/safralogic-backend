package com.safralogic.backend.modules.zarc.domain.dto;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;

/** O plano de plantio da safra em andamento do talhão. */
public record ActiveSeasonPlan(Long cycleId, ZarcCyclePlan plan) {
}
