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
import com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost;
import com.safralogic.backend.modules.inventory.domain.port.InputCostPort;
import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
import com.safralogic.backend.modules.operation.domain.port.OperationCostPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Resultado econômico da safra: lança ou corrige a colheita (só na safra em andamento, que o CycleAccessGuard confere
 * antes; a regra da área fica na entidade) e junta o custo das operações (uma consulta para todas as safras pedidas) com a colheita na conta
 * da Embrapa. Antes da colheita, o custo por hectare usa a área do talhão.
 *
 * <p>
 * O custo total soma o que foi informado nas operações com o custo dos insumos que o estoque baixou (a conta
 * do custo médio, já sem os estornos). Sem estoque, a soma é o custo informado, igual a antes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CycleSeasonService {

    private final CycleSavePort savePort;
    private final CycleListPort listPort;
    private final OperationCostPort costPort;
    private final InputCostPort inputCostPort;

    @Transactional
    public Cycle recordHarvest(OwnedCycle owned, RecordHarvestDomainRequest request) {
        Cycle cycle = owned.cycle();
        cycle.recordHarvest(request.harvestedBags(), request.harvestedAreaHectares(), request.salePricePerBag(),
                owned.field().getArea());
        Cycle saved = savePort.save(cycle);
        log.info("Colheita lançada: cycleId={}", saved.getId());
        return saved;
    }

    /** Devolve a colheita aos valores de antes (o Desfazer do assistente); a safra em andamento é conferida antes, no guard. */
    @Transactional
    public Cycle restoreHarvest(Cycle cycle, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag) {
        cycle.restoreHarvest(bags, areaHectares, pricePerBag);
        Cycle saved = savePort.save(cycle);
        log.info("Colheita devolvida ao estado anterior: cycleId={}", saved.getId());
        return saved;
    }

    /** Informa, corrige ou apaga o preço esperado da saca; a safra em andamento é conferida antes, no guard. */
    @Transactional
    public Cycle changeExpectedSalePrice(Cycle cycle, BigDecimal price) {
        cycle.changeExpectedSalePrice(price);
        Cycle saved = savePort.save(cycle);
        log.info("Preço esperado da saca alterado: cycleId={}", saved.getId());
        return saved;
    }

    public CycleSeasonResult resultOf(OwnedCycle owned) {
        Cycle cycle = owned.cycle();
        return calculate(cycle, owned.field(), costsOf(List.of(cycle)), inputCostsOf(List.of(cycle)));
    }

    /** As safras do talhão, da mais recente para a mais antiga, como na lista de safras. */
    public List<CycleSeasonResult> resultsOf(Field field) {
        List<Cycle> cycles = listPort.findAllByFieldId(field.getId());
        Map<Long, CycleCostSummary> costs = costsOf(cycles);
        Map<Long, BigDecimal> inputCosts = inputCostsOf(cycles);
        return cycles.stream().map(cycle -> calculate(cycle, field, costs, inputCosts)).toList();
    }

    private Map<Long, BigDecimal> inputCostsOf(List<Cycle> cycles) {
        List<Long> ids = cycles.stream().map(Cycle::getId).toList();
        return inputCostPort.summarizeByCycle(ids).stream()
                .collect(Collectors.toMap(CycleInputCost::cycleId, CycleInputCost::totalCost));
    }

    private Map<Long, CycleCostSummary> costsOf(List<Cycle> cycles) {
        List<Long> ids = cycles.stream().map(Cycle::getId).toList();
        // Operação que gastou insumo do estoque tem custo, mesmo sem o custo informado à mão.
        return costPort.summarizeByCycle(ids, inputCostPort.operationIdsWithCost(ids)).stream()
                .collect(Collectors.toMap(CycleCostSummary::cycleId, Function.identity()));
    }

    private CycleSeasonResult calculate(Cycle cycle, Field field, Map<Long, CycleCostSummary> costs,
            Map<Long, BigDecimal> inputCosts) {
        CycleCostSummary cost = costs.get(cycle.getId());
        BigDecimal informed = cost == null ? null : cost.totalCost();
        BigDecimal fromStock = inputCosts.get(cycle.getId());
        BigDecimal totalCost = informed == null ? fromStock : fromStock == null ? informed : informed.add(fromStock);
        BigDecimal area = cycle.getHarvestedAreaHectares() != null ? cycle.getHarvestedAreaHectares()
                : field.getArea();
        SeasonResult result = SeasonResult.calculate(
                totalCost,
                cost == null ? 0 : cost.operationsWithoutCost(),
                area, cycle.getHarvestedBags(), cycle.getSalePricePerBag(), cycle.getExpectedSalePricePerBag());
        return new CycleSeasonResult(cycle, result);
    }
}
