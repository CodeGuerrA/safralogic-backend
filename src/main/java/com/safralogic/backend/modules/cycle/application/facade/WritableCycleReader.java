package com.safralogic.backend.modules.cycle.application.facade;

import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;

/** Papel de quem anexa algo à safra de um usuário (hoje, o plano de plantio do ZARC): dono e safra em andamento. */
public interface WritableCycleReader {

    /** A safra do usuário (404 se for de outra conta) e, depois do dono, recusa a safra encerrada (422, só leitura). */
    CycleRef requireWritableCycle(Long cycleId, String userId);
}
