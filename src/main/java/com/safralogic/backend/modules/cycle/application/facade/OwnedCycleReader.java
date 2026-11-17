package com.safralogic.backend.modules.cycle.application.facade;

import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;

/** Papel de quem lê a safra de um usuário (hoje, o plano de plantio do ZARC no relatório): confere o dono. */
public interface OwnedCycleReader {

    /** A safra do usuário; a de outra conta e a que não existe respondem igual (404). */
    CycleRef findOwnedCycle(Long cycleId, String userId);
}
