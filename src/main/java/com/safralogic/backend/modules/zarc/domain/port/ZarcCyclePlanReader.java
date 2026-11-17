package com.safralogic.backend.modules.zarc.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;

/** Papel de quem só lê o plano de plantio da safra. A posse da safra se confere antes. */
public interface ZarcCyclePlanReader {

    Optional<ZarcCyclePlan> findByCycleId(Long cycleId);
}
