package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.CycleSummary;

/** Papel de quem lista as safras de um talhão do usuário (hoje, a granulometria do ZARC); confere o dono do talhão. */
public interface FieldCyclesLister {

    List<CycleSummary> listCyclesByField(Long fieldId, String userId);
}
