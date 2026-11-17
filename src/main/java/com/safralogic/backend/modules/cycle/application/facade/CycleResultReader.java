package com.safralogic.backend.modules.cycle.application.facade;

import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;

/** Papel de quem lê o resultado econômico de uma safra do usuário; confere o dono. */
public interface CycleResultReader {

    /** Resultado econômico da safra (custo, colheita e as contas da Embrapa). */
    CycleSeasonResult findResult(Long cycleId, String userId);
}
