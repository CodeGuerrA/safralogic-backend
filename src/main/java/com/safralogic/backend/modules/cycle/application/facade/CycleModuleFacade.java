package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleModuleFacade {

    Cycle createCycle(CreateCycleDomainRequest request);

    Cycle completeCycle(CompleteCycleDomainRequest request);

    List<Cycle> listCyclesByField(Long fieldId);
    Cycle findById(Long cycleId);
}
