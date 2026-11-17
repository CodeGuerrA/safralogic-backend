package com.safralogic.backend.modules.zarc.domain.dto;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;

/** O plano da safra em andamento e a avaliação da data prevista. */
public record SeasonPlanView(Long cycleId, ZarcCyclePlan plan, PlantingEvaluation evaluation) {
}
