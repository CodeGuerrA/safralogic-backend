package com.safralogic.backend.modules.zarc.domain.dto;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;

/** O plano gravado e o veredito do ZARC sobre a data prevista. */
public record SavedPlan(ZarcCyclePlan plan, PlantingEvaluation evaluation) {
}
