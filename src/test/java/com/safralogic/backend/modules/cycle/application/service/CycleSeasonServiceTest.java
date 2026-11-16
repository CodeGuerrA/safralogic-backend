package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost;
import com.safralogic.backend.modules.inventory.domain.port.InputCostPort;
import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
import com.safralogic.backend.modules.operation.domain.port.OperationCostPort;

@ExtendWith(MockitoExtension.class)
class CycleSeasonServiceTest {

    @Mock private OperationCostPort costPort;
    @Mock private InputCostPort inputCostPort;
    @Mock private CycleListPort listPort;
    @Mock private CycleSavePort savePort;

    private CycleSeasonService service() {
        return new CycleSeasonService(savePort, listPort, costPort, inputCostPort);
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static final Field FIELD = Field.builder().id(7L).area(bd("10")).build();

    @Test
    void theResultUsesTheHarvestedArea_andTheCostOfTheCycle() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).harvestedBags(bd("400")).harvestedAreaHectares(bd("8"))
                .salePricePerBag(bd("70")).build();
        when(costPort.summarizeByCycle(List.of(5L), List.of()))
                .thenReturn(List.of(new CycleCostSummary(5L, bd("12000"), 6, 1)));

        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.cycle()).isSameAs(cycle);
        assertThat(result.result().costPerHectare()).isEqualByComparingTo("1500.00"); // 12.000 / 8 ha
        assertThat(result.result().productivityBagsPerHectare()).isEqualByComparingTo("50.00");
        assertThat(result.result().operationsWithoutCost()).isEqualTo(1);
    }

    @Test
    void theCostOfTheStockInputs_isAddedToTheInformedCost() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        when(costPort.summarizeByCycle(List.of(5L), List.of()))
                .thenReturn(List.of(new CycleCostSummary(5L, bd("2000"), 2, 0)));
        when(inputCostPort.summarizeByCycle(List.of(5L))).thenReturn(List.of(new CycleInputCost(5L, bd("1000"))));

        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.result().totalCost()).isEqualByComparingTo("3000.00");
        assertThat(result.result().costPerHectare()).isEqualByComparingTo("300.00"); // 3.000 / 10 ha
    }

    @Test
    void aCycleWithOnlyStockInputs_hasTheirCostAsTotal() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        when(inputCostPort.summarizeByCycle(List.of(5L))).thenReturn(List.of(new CycleInputCost(5L, bd("800"))));

        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.result().totalCost()).isEqualByComparingTo("800.00");
    }

    @Test
    void beforeTheHarvest_theCostPerHectareUsesTheFieldArea() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        when(costPort.summarizeByCycle(List.of(5L), List.of()))
                .thenReturn(List.of(new CycleCostSummary(5L, bd("2000"), 2, 0)));

        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.result().areaHectares()).isEqualByComparingTo("10");
        assertThat(result.result().costPerHectare()).isEqualByComparingTo("200.00");
    }

    @Test
    void aCycleWithoutOperations_hasNoCost() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        when(costPort.summarizeByCycle(List.of(5L), List.of())).thenReturn(List.of());

        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.result().totalCost()).isNull();
        assertThat(result.result().operationsWithoutCost()).isZero();
    }

    @Test
    void theComparisonAsksTheCostsOfEveryCycleInOneQuery_keepingTheNewestFirst() {
        Cycle newest = Cycle.builder().id(9L).fieldId(7L).build();
        Cycle oldest = Cycle.builder().id(3L).fieldId(7L).harvestedBags(bd("500")).build();
        when(listPort.findAllByFieldId(7L)).thenReturn(List.of(newest, oldest));
        when(costPort.summarizeByCycle(anyCollection(), anyCollection())).thenReturn(List.of(
                new CycleCostSummary(3L, bd("15339.50"), 8, 0), new CycleCostSummary(9L, bd("1000"), 1, 0)));

        List<CycleSeasonResult> results = service().resultsOf(FIELD);

        assertThat(results).extracting(r -> r.cycle().getId()).containsExactly(9L, 3L);
        assertThat(results.get(0).result().totalCost()).isEqualByComparingTo("1000.00");
        assertThat(results.get(1).result().costPerHectare()).isEqualByComparingTo("1533.95");
        verify(costPort, times(1)).summarizeByCycle(anyCollection(), anyCollection());
    }

    @Test
    void operationsCoveredByStockCost_areHandedToTheCostPort_soTheyAreNotCountedAsWithoutCost() {
        when(inputCostPort.operationIdsWithCost(List.of(5L))).thenReturn(List.of(11L));
        when(costPort.summarizeByCycle(List.of(5L), List.of(11L)))
                .thenReturn(List.of(new CycleCostSummary(5L, null, 2, 1)));
        when(inputCostPort.summarizeByCycle(List.of(5L))).thenReturn(List.of(new CycleInputCost(5L, bd("300"))));

        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.result().operationsWithoutCost()).isEqualTo(1);
        assertThat(result.result().totalCost()).isEqualByComparingTo("300");
        verify(costPort).summarizeByCycle(List.of(5L), List.of(11L));
    }

    @Test
    void theExpectedPrice_isSavedOnTheCycle() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).status(com.safralogic.backend.modules.cycle.domain.enums.CycleStatus.ACTIVE).build();
        when(savePort.save(cycle)).thenReturn(cycle);

        Cycle saved = service().changeExpectedSalePrice(cycle, bd("120.00"));

        assertThat(saved.getExpectedSalePricePerBag()).isEqualByComparingTo("120.00");
        verify(savePort).save(cycle);
    }

    @Test
    void beforeTheHarvest_theResultGivesTheBreakEvenWithTheExpectedPrice() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).expectedSalePricePerBag(bd("100")).build();
        when(costPort.summarizeByCycle(List.of(5L), List.of()))
                .thenReturn(List.of(new CycleCostSummary(5L, bd("12000"), 2, 0)));

        CycleSeasonResult result = service().resultOf(new OwnedCycle(cycle, FIELD));

        assertThat(result.result().breakEvenBagsPerHectare()).isEqualByComparingTo("12.00"); // 1.200/ha ÷ R$ 100
        assertThat(result.result().breakEvenPriceSource())
                .isEqualTo(com.safralogic.backend.modules.cycle.domain.enums.BreakEvenPriceSource.EXPECTED);
        assertThat(result.result().grossRevenue()).isNull();
    }
}
