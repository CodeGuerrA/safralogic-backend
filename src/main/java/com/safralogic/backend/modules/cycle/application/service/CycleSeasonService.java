package com.safralogic.backend.modules.cycle.application.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
import com.safralogic.backend.modules.operation.domain.port.OperationCostPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Resultado econômico da safra: lança ou corrige a colheita (só na safra em andamento, que o CycleAccessGuard confere
 * antes; a regra da área fica na entidade) e junta o custo das operações (uma consulta para todas as safras pedidas) com a colheita na conta
 * da Embrapa. Antes da colheita, o custo por hectare usa a área do talhão.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CycleSeasonService {

    private final CycleSavePort savePort;
    private final CycleListPort listPort;
    private final OperationCostPort costPort;

    @Transactional
    public Cycle recordHarvest(OwnedCycle owned, RecordHarvestDomainRequest request) {
        Cycle cycle = owned.cycle();
        cycle.recordHarvest(request.harvestedBags(), request.harvestedAreaHectares(), request.salePricePerBag(),
                owned.field().getArea());
        Cycle saved = savePort.save(cycle);
        log.info("Colheita lançada: cycleId={}", saved.getId());
        return saved;
    }

    public CycleSeasonResult resultOf(OwnedCycle owned) {
        Cycle cycle = owned.cycle();
        Map<Long, CycleCostSummary> costs = costsOf(List.of(cycle));
        return calculate(cycle, owned.field(), costs);
    }

    /** As safras do talhão, da mais recente para a mais antiga, como na lista de safras. */
    public List<CycleSeasonResult> resultsOf(Field field) {
        List<Cycle> cycles = listPort.findAllByFieldId(field.getId());
        Map<Long, CycleCostSummary> costs = costsOf(cycles);
        return cycles.stream().map(cycle -> calculate(cycle, field, costs)).toList();
    }

    private Map<Long, CycleCostSummary> costsOf(List<Cycle> cycles) {
        List<Long> ids = cycles.stream().map(Cycle::getId).toList();
        return costPort.summarizeByCycle(ids).stream()
                .collect(Collectors.toMap(CycleCostSummary::cycleId, Function.identity()));
    }

    private CycleSeasonResult calculate(Cycle cycle, Field field, Map<Long, CycleCostSummary> costs) {
        CycleCostSummary cost = costs.get(cycle.getId());
        BigDecimal area = cycle.getHarvestedAreaHectares() != null ? cycle.getHarvestedAreaHectares()
                : field.getArea();
        SeasonResult result = SeasonResult.calculate(
                cost == null ? null : cost.totalCost(),
                cost == null ? 0 : cost.operationsWithoutCost(),
                area, cycle.getHarvestedBags(), cycle.getSalePricePerBag());
        return new CycleSeasonResult(cycle, result);
    }
}
