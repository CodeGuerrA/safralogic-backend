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

    @Test
    void expectedPrice_inAnActiveCycle_isStored() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();

        cycle.changeExpectedSalePrice(bd("120.00"));

        assertThat(cycle.getExpectedSalePricePerBag()).isEqualByComparingTo("120.00");
    }

    @Test
    void expectedPrice_null_clearsIt() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).expectedSalePricePerBag(bd("120")).build();

        cycle.changeExpectedSalePrice(null);

        assertThat(cycle.getExpectedSalePricePerBag()).isNull();
    }

    @Test
    void expectedPrice_zeroOrNegative_isRefusedWithoutChangingAnything() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).expectedSalePricePerBag(bd("120")).build();

        assertThatThrownBy(() -> cycle.changeExpectedSalePrice(BigDecimal.ZERO))
                .isInstanceOf(CycleHarvestException.class);
        assertThatThrownBy(() -> cycle.changeExpectedSalePrice(bd("-1")))
                .isInstanceOf(CycleHarvestException.class);

        assertThat(cycle.getExpectedSalePricePerBag()).isEqualByComparingTo("120");
    }

    @Test
    void expectedPrice_inACompletedCycle_isRefusedAsReadOnly() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).expectedSalePricePerBag(bd("120")).build();

        assertThatThrownBy(() -> cycle.changeExpectedSalePrice(bd("90")))
                .isInstanceOfSatisfying(CycleHarvestException.class, e -> assertThat(e.getErrorCode())
                        .isEqualTo(CycleErrorCode.CYCLE_READ_ONLY));
        assertThatThrownBy(() -> cycle.changeExpectedSalePrice(null))
                .isInstanceOf(CycleHarvestException.class);

        assertThat(cycle.getExpectedSalePricePerBag()).isEqualByComparingTo("120");
    }

    // ---------- as regras dos números da colheita (fonte única: a API e o assistente) ----------

    @Test
    void isValidHarvest_acceptsTheRomaneioFigures_andTheOptionalOnes() {
        assertThat(Cycle.isValidHarvest(bd("500"), null, null)).isTrue();
        assertThat(Cycle.isValidHarvest(bd("0"), bd("8.5"), bd("70.00"))).isTrue();
        assertThat(Cycle.isValidHarvest(bd("1234567890.12"), bd("12345678.1234"), bd("12345678.99"))).isTrue();
    }

    @Test
    void isValidHarvest_refusesWhatTheApiRefuses() {
        assertThat(Cycle.isValidHarvest(null, null, null)).as("sem sacas").isFalse();
        assertThat(Cycle.isValidHarvest(bd("-1"), null, null)).as("sacas negativas").isFalse();
        assertThat(Cycle.isValidHarvest(bd("10.001"), null, null)).as("3 casas nas sacas").isFalse();
        assertThat(Cycle.isValidHarvest(bd("12345678901"), null, null)).as("11 dígitos inteiros").isFalse();
        assertThat(Cycle.isValidHarvest(bd("500"), bd("0"), null)).as("área zero").isFalse();
        assertThat(Cycle.isValidHarvest(bd("500"), bd("1.00001"), null)).as("5 casas na área").isFalse();
        assertThat(Cycle.isValidHarvest(bd("500"), null, bd("0"))).as("preço zero").isFalse();
        assertThat(Cycle.isValidHarvest(bd("500"), null, bd("70.001"))).as("preço com 3 casas").isFalse();
    }

    @Test
    void recordHarvest_withInvalidFigures_isRefusedWithoutChangingAnything() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();

        assertThatThrownBy(() -> cycle.recordHarvest(bd("-5"), null, null, bd("10")))
                .isInstanceOfSatisfying(CycleHarvestException.class, e -> assertThat(e.getErrorCode())
                        .isEqualTo(CycleErrorCode.CYCLE_HARVEST_INVALID_VALUE));

        assertThat(cycle.getHarvestedBags()).isNull();
    }

    @Test
    void restoreHarvest_putsBackTheExactPreviousValues_withoutFillingTheAreaFromTheField() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();
        cycle.recordHarvest(bd("500"), null, bd("70"), bd("10"));

        cycle.restoreHarvest(null, null, null);

        assertThat(cycle.getHarvestedBags()).isNull();
        assertThat(cycle.getHarvestedAreaHectares()).isNull();
        assertThat(cycle.getSalePricePerBag()).isNull();
    }
}
