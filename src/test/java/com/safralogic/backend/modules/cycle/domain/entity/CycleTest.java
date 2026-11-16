package com.safralogic.backend.modules.cycle.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.exception.CycleHarvestException;

class CycleTest {

    @Test
    void should_markAsCompletedWithEndDate_when_complete() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();

        cycle.complete(LocalDate.of(2026, 11, 9));

        assertThat(cycle.getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(cycle.getEndDate()).isEqualTo(LocalDate.of(2026, 11, 9));
    }

    @Test
    void isCompleted_isTrueOnlyAfterTheCycleIsCompleted() {
        Cycle cycle = Cycle.builder().id(1L).build();

        assertThat(cycle.isCompleted()).isFalse();
        cycle.complete(LocalDate.of(2026, 11, 9));
        assertThat(cycle.isCompleted()).isTrue();
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @Test
    void recordHarvest_withoutArea_usesTheWholeField() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();

        cycle.recordHarvest(bd("500"), null, bd("70.00"), bd("10.0000"));

        assertThat(cycle.getHarvestedBags()).isEqualByComparingTo("500");
        assertThat(cycle.getHarvestedAreaHectares()).isEqualByComparingTo("10");
        assertThat(cycle.getSalePricePerBag()).isEqualByComparingTo("70");
    }

    @Test
    void recordHarvest_aPartOfTheField_keepsTheHarvestedArea() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();

        cycle.recordHarvest(bd("400"), bd("8.5"), null, bd("10"));

        assertThat(cycle.getHarvestedAreaHectares()).isEqualByComparingTo("8.5");
        assertThat(cycle.getSalePricePerBag()).isNull();
    }

    @Test
    void recordHarvest_areaLargerThanTheField_isRefusedWithoutChangingAnything() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).harvestedBags(bd("10")).build();

        assertThatThrownBy(() -> cycle.recordHarvest(bd("500"), bd("10.01"), bd("70"), bd("10")))
                .isInstanceOfSatisfying(CycleHarvestException.class, e -> assertThat(e.getErrorCode())
                        .isEqualTo(CycleErrorCode.CYCLE_HARVEST_AREA_EXCEEDS_FIELD));

        assertThat(cycle.getHarvestedBags()).isEqualByComparingTo("10");
        assertThat(cycle.getHarvestedAreaHectares()).isNull();
    }

    @Test
    void recordHarvest_onACompletedCycle_correctsThePreviousHarvest() {
        // O romaneio chega depois do encerramento: a colheita da safra concluída pode ser lançada e corrigida.
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).harvestedBags(bd("450"))
                .salePricePerBag(bd("65")).build();

        cycle.recordHarvest(bd("500"), bd("10"), null, bd("10"));

        assertThat(cycle.getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(cycle.getHarvestedBags()).isEqualByComparingTo("500");
        assertThat(cycle.getSalePricePerBag()).isNull();
    }
}
