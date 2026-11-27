package com.safralogic.backend.modules.cycle.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.CycleSeasonService;
import com.safralogic.backend.modules.cycle.application.service.OwnedCycle;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * A escrita da safra pelo assistente (iniciar, lançar a colheita e devolvê-la), numa fachada por assunto: a
 * {@link CycleModuleFacade} é uma das fachadas largas e não ganha método novo. Toda operação confere o dono do
 * talhão primeiro (404 para outra conta) e, na colheita, a safra em andamento (422 se encerrada).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CycleSeasonFacade implements SeasonWriter {

    private final CycleAccessGuard guard;
    private final CreateCycleService createCycleService;
    private final CycleSeasonService cycleSeasonService;

    @Override
    public SeasonView startSeason(Long fieldId, String userId, LocalDate startedOn) {
        guard.requireOwnedField(fieldId, userId);
        log.info("Facade: iniciando safra. fieldId={}", fieldId);
        return SeasonView.of(createCycleService.execute(new CreateCycleDomainRequest(fieldId, userId, null, startedOn)));
    }

    @Override
    public SeasonView recordHarvest(Long cycleId, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            String userId) {
        OwnedCycle owned = guard.requireOwnedWithField(cycleId, userId);
        guard.requireWritable(owned.cycle());
        log.info("Facade: lançando colheita. cycleId={}", cycleId);
        return SeasonView.of(cycleSeasonService.recordHarvest(owned,
                new RecordHarvestDomainRequest(cycleId, bags, areaHectares, pricePerBag)));
    }

    @Override
    public SeasonView restoreHarvest(Long cycleId, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            String userId) {
        var cycle = guard.requireOwnedWritable(cycleId, userId);
        log.info("Facade: devolvendo a colheita ao estado anterior. cycleId={}", cycleId);
        return SeasonView.of(cycleSeasonService.restoreHarvest(cycle, bags, areaHectares, pricePerBag));
    }
}
