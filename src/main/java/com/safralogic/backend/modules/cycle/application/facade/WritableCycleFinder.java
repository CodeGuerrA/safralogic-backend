package com.safralogic.backend.modules.cycle.application.facade;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem vai criar, alterar, excluir, finalizar ou reabrir algo que pertence à safra: dono e safra em andamento. */
public interface WritableCycleFinder {

    /**
     * Confere que a safra é do usuário (404 se não for) e que está em andamento (422 se encerrada). Para quem vai
     * criar, alterar, excluir, finalizar ou reabrir algo que pertence à safra.
     */
    Cycle requireWritable(Long cycleId, String userId);
}
