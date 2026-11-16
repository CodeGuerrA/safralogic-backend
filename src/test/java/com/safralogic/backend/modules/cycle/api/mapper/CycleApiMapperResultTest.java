package com.safralogic.backend.modules.cycle.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.api.dto.response.CycleResultResponse;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.enums.BreakEvenPriceSource;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

class CycleApiMapperResultTest {

    @Test
    void eachNumberGoesToItsOwnField() {
        Cycle cycle = Cycle.builder().id(5L).name("Safra Soja 2025/26").culture("Soja")
                .startDate(LocalDate.of(2025, 10, 1)).endDate(LocalDate.of(2026, 3, 1)).status(CycleStatus.COMPLETED)
                .build();
        var result = SeasonResult.calculate(new BigDecimal("15339.50"), 2, BigDecimal.TEN,
                new BigDecimal("500"), new BigDecimal("70"), null);

        CycleResultResponse response = new CycleApiMapperImpl().toResultResponse(new CycleSeasonResult(cycle, result));

        assertThat(response.cycleId()).isEqualTo(5L);
        assertThat(response.name()).isEqualTo("Safra Soja 2025/26");
        assertThat(response.status()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(response.totalCost()).isEqualByComparingTo("15339.50");
        assertThat(response.operationsWithoutCost()).isEqualTo(2);
        assertThat(response.costPerHectare()).isEqualByComparingTo("1533.95");
        assertThat(response.productivityBagsPerHectare()).isEqualByComparingTo("50.00");
        assertThat(response.costPerBag()).isEqualByComparingTo("30.68");
        assertThat(response.grossRevenue()).isEqualByComparingTo("35000.00");
        assertThat(response.operationalProfit()).isEqualByComparingTo("19660.50");
        assertThat(response.profitabilityPercent()).isEqualByComparingTo("56.17");
        assertThat(response.breakEvenBagsPerHectare()).isEqualByComparingTo("21.91");
        assertThat(response.harvestedBags()).isEqualByComparingTo("500");
        assertThat(response.salePricePerBag()).isEqualByComparingTo("70");
        assertThat(response.areaHectares()).isEqualByComparingTo("10");
    }

    @Test
    void theBreakEvenPriceAndItsSourceReachTheResponse() {
        Cycle cycle = Cycle.builder().id(5L).name("Safra").culture("Soja").startDate(LocalDate.of(2025, 10, 1))
                .status(CycleStatus.ACTIVE).expectedSalePricePerBag(new BigDecimal("70.00")).build();
        var result = SeasonResult.calculate(new BigDecimal("15339.50"), 0, BigDecimal.TEN, null, null,
                cycle.getExpectedSalePricePerBag());

        CycleResultResponse response = new CycleApiMapperImpl().toResultResponse(new CycleSeasonResult(cycle, result));

        assertThat(response.expectedSalePricePerBag()).isEqualByComparingTo("70.00");
        assertThat(response.breakEvenPriceSource()).isEqualTo(BreakEvenPriceSource.EXPECTED);
        assertThat(response.breakEvenBagsPerHectare()).isEqualByComparingTo("21.91");
    }
}
