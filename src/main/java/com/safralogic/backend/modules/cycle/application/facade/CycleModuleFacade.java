package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/**
 * Entrada do módulo de ciclos. Toda operação recebe o usuário e confere a posse
 * do talhão (SEC-02): não há busca de ciclo sem dono.
 */
public interface CycleModuleFacade {

    Cycle createCycle(CreateCycleDomainRequest request, String userId);

    Cycle completeCycle(CompleteCycleDomainRequest request, String userId);

    List<Cycle> listCyclesByField(Long fieldId, String userId);
    Cycle findById(Long cycleId, String userId);

    /** Lança ou corrige a colheita da safra, ativa ou concluída. */
    Cycle recordHarvest(RecordHarvestDomainRequest request, String userId);
}
