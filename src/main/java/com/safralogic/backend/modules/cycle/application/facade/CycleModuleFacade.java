package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleModuleFacade {

    Cycle createCycle(CreateCycleDomainRequest request);

    Cycle findCycleById(Long id);

    List<Cycle> listCyclesByField(Long fieldId);

    Cycle updateCycle(UpdateCycleDomainRequest request);

    void deleteCycle(Long id);
}
