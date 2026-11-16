package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Lança ou corrige a colheita da safra, ativa ou concluída. A regra da área fica na entidade. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordHarvestService {

    private final CycleSavePort savePort;

    @Transactional
    public Cycle execute(OwnedCycle owned, RecordHarvestDomainRequest request) {
        Cycle cycle = owned.cycle();
        cycle.recordHarvest(request.harvestedBags(), request.harvestedAreaHectares(), request.salePricePerBag(),
                owned.field().getArea());
        Cycle saved = savePort.save(cycle);
        log.info("Colheita lançada: cycleId={}", saved.getId());
        return saved;
    }
}
