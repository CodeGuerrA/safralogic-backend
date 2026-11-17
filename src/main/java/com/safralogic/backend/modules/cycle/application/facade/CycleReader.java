package com.safralogic.backend.modules.cycle.application.facade;

import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem lê uma safra do usuário e o resultado dela (hoje, o relatório); confere o dono. */
public interface CycleReader {

    Cycle findById(Long cycleId, String userId);

    /** Resultado econômico da safra (custo, colheita e as contas da Embrapa). */
    CycleSeasonResult findResult(Long cycleId, String userId);
}
