package com.safralogic.backend.modules.cycle.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CompleteCycleService;
import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.CycleSeasonService;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;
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
    private final CycleSeasonService cycleSeasonService;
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
    public Cycle requireWritable(Long cycleId, String userId) {
        return guard.requireOwnedWritable(cycleId, userId);
    }

    @Override
    public Cycle recordHarvest(RecordHarvestDomainRequest request, String userId) {
        var owned = guard.requireOwnedWithField(request.cycleId(), userId);
        guard.requireWritable(owned.cycle());
        log.info("Facade: lançando colheita. cycleId={}", request.cycleId());
        return cycleSeasonService.recordHarvest(owned, request);
    }

    @Override
    public Cycle changeExpectedSalePrice(Long cycleId, BigDecimal price, String userId) {
        // Dono primeiro (404 igual ao de safra inexistente), depois a situação (422 se encerrada).
        Cycle cycle = guard.requireOwnedWritable(cycleId, userId);
        log.info("Facade: alterando o preço esperado da saca. cycleId={}", cycleId);
        return cycleSeasonService.changeExpectedSalePrice(cycle, price);
    }

    @Override
    public SeasonView startSeason(Long fieldId, String userId, LocalDate startedOn) {
        return SeasonView.of(createCycle(new CreateCycleDomainRequest(fieldId, userId, null, startedOn), userId));
    }

    @Override
    public SeasonView recordHarvest(Long cycleId, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            String userId) {
        return SeasonView.of(recordHarvest(new RecordHarvestDomainRequest(cycleId, bags, areaHectares, pricePerBag),
                userId));
    }

    @Override
    public SeasonView restoreHarvest(Long cycleId, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            String userId) {
        Cycle cycle = guard.requireOwnedWritable(cycleId, userId);
        log.info("Facade: devolvendo a colheita ao estado anterior. cycleId={}", cycleId);
        return SeasonView.of(cycleSeasonService.restoreHarvest(cycle, bags, areaHectares, pricePerBag));
    }

    @Override
    public CycleSeasonResult findResult(Long cycleId, String userId) {
        return cycleSeasonService.resultOf(guard.requireOwnedWithField(cycleId, userId));
    }

    @Override
    public List<CycleSeasonResult> listResultsByField(Long fieldId, String userId) {
        return cycleSeasonService.resultsOf(guard.requireOwnedField(fieldId, userId));
    }
}
