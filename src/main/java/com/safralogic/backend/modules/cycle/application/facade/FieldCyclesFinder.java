package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem lista as safras de um talhão do usuário com a {@link Cycle} inteira; confere o dono do talhão. */
public interface FieldCyclesFinder {

    List<Cycle> listCyclesByField(Long fieldId, String userId);
}
