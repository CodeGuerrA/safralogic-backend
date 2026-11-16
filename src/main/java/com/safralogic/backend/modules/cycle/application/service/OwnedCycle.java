package com.safralogic.backend.modules.cycle.application.service;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;

/** A safra e o talhão dela, já conferidos como do usuário (a área do talhão entra na colheita e no resultado). */
public record OwnedCycle(Cycle cycle, Field field) {
}
