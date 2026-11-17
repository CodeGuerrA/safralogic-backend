package com.safralogic.backend.modules.zarc.domain.port;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;

/** Papel de quem grava o plano de plantio da safra. A posse da safra se confere antes. */
public interface ZarcCyclePlanWriter {

    /** Grava ou troca o plano da safra: o mesmo plano gravado duas vezes deixa o mesmo estado. */
    void save(Long cycleId, ZarcCyclePlan plan, String userId);
}
