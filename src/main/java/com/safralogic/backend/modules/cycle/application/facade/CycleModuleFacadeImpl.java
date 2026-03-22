package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CompleteCycleService;
import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.FindCycleByIdService;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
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
    private final FindCycleByIdService findCycleByIdService;

    @Override
    public Cycle createCycle(CreateCycleDomainRequest request) {
        log.info("Facade: criando ciclo. fieldId={}", request.fieldId());
        return createCycleService.execute(request);
    }

    @Override
    public Cycle completeCycle(CompleteCycleDomainRequest request) {
        log.info("Facade: finalizando ciclo. id={}", request.cycleId());
        return completeCycleService.execute(request);
    }

    @Override
    public List<Cycle> listCyclesByField(Long fieldId) {
        log.debug("Facade: listando ciclos do talhao. fieldId={}", fieldId);
        return listCyclesService.execute(fieldId);
    }

    @Override
    public Cycle findById(Long cycleId) {
        log.debug("Facade: buscando ciclo por id. cycleId={}", cycleId);
        return findCycleByIdService.execute(cycleId);
    }
}
