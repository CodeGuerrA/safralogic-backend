package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CompleteCycleService;
import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.CycleResultService;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.application.service.RecordHarvestService;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CycleModuleFacadeImpl implements CycleModuleFacade {

    private final CreateCycleService createCycleService;
    private final CompleteCycleService completeCycleService;
    private final ListCyclesService listCyclesService;
    private final RecordHarvestService recordHarvestService;
    private final CycleResultService cycleResultService;
    private final CycleAccessGuard guard;

    @Override
    public Cycle createCycle(CreateCycleDomainRequest request, String userId) {
        guard.requireOwnedField(request.fieldId(), userId);
        log.info("Facade: criando ciclo. fieldId={}", request.fieldId());
        return createCycleService.execute(request);
    }

    @Override
    public Cycle completeCycle(CompleteCycleDomainRequest request, String userId) {
        guard.requireOwned(request.cycleId(), userId);
        log.info("Facade: finalizando ciclo. id={}", request.cycleId());
        return completeCycleService.execute(request);
    }

    @Override
    public List<Cycle> listCyclesByField(Long fieldId, String userId) {
        guard.requireOwnedField(fieldId, userId);
        log.debug("Facade: listando ciclos do talhao. fieldId={}", fieldId);
        return listCyclesService.execute(fieldId);
    }

    @Override
    public Cycle findById(Long cycleId, String userId) {
        log.debug("Facade: buscando ciclo por id. cycleId={}", cycleId);
        return guard.requireOwned(cycleId, userId);
    }

    @Override
    public Cycle recordHarvest(RecordHarvestDomainRequest request, String userId) {
        var owned = guard.requireOwnedWithField(request.cycleId(), userId);
        log.info("Facade: lançando colheita. cycleId={}", request.cycleId());
        return recordHarvestService.execute(owned, request);
    }

    @Override
    public CycleSeasonResult findResult(Long cycleId, String userId) {
        return cycleResultService.resultOf(guard.requireOwnedWithField(cycleId, userId));
    }

    @Override
    public List<CycleSeasonResult> listResultsByField(Long fieldId, String userId) {
        return cycleResultService.resultsOf(guard.requireOwnedField(fieldId, userId));
    }
}
