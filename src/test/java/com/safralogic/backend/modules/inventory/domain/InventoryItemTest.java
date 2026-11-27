package com.safralogic.backend.modules.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.enums.StockStatus;
import com.safralogic.backend.modules.inventory.domain.exception.InventoryRuleException;

class InventoryItemTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static InventoryItem item() {
        return InventoryItem.builder().id(1L).farmId(2L).userId("ana").name("Ureia 45%")
                .category(InputCategory.FERTILIZER).unit(InventoryUnit.KG).build();
    }

    @Test
    void theFirstEntry_setsTheAverageCostToItsPrice() {
        InventoryItem item = item();

        StockMovement entry = item.registerEntry(bd("100"), bd("2.50"), DAY, null, "ana");

        assertThat(item.getBalance()).isEqualByComparingTo("100");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.5000");
        assertThat(entry.getType()).isEqualTo(MovementType.ENTRY);
        assertThat(entry.getQuantity()).isEqualByComparingTo("100");
        assertThat(entry.getTotalCost()).isEqualByComparingTo("250.00");
    }

    @Test
    void aSecondEntryAtAnotherPrice_weightsTheAverageCost() {
        InventoryItem item = item();
        item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana");

        item.registerEntry(bd("300"), bd("3.00"), DAY, null, "ana");

        // (100 x 2,00 + 300 x 3,00) / 400 = 2,75
        assertThat(item.getBalance()).isEqualByComparingTo("400");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.7500");
    }

    @Test
    void anOutput_costsTheCurrentAverage_andDoesNotChangeIt() {
        InventoryItem item = item();
        item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana");
        item.registerEntry(bd("300"), bd("3.00"), DAY, null, "ana");

        StockMovement output = item.registerOutput(bd("40"), DAY, 9L, 5L, "ana");

        assertThat(item.getBalance()).isEqualByComparingTo("360");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.7500");
        assertThat(output.getQuantity()).isEqualByComparingTo("-40");
        assertThat(output.getUnitCost()).isEqualByComparingTo("2.7500");
        assertThat(output.getTotalCost()).isEqualByComparingTo("-110.00");
        assertThat(output.getOperationId()).isEqualTo(9L);
        assertThat(output.getCycleId()).isEqualTo(5L);
    }

    @Test
    void anOutputBeyondTheBalance_isRefused_andNothingChanges() {
        InventoryItem item = item();
        item.registerEntry(bd("10"), bd("2.00"), DAY, null, "ana");

        assertThatThrownBy(() -> item.registerOutput(bd("10.001"), DAY, 9L, 5L, "ana"))
                .isInstanceOfSatisfying(InventoryRuleException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK));
        assertThat(item.getBalance()).isEqualByComparingTo("10");
    }

    @Test
    void anOutputOfTheWholeBalance_isAllowed() {
        InventoryItem item = item();
        item.registerEntry(bd("10"), bd("2.00"), DAY, null, "ana");

        item.registerOutput(bd("10"), DAY, 9L, 5L, "ana");

        assertThat(item.getBalance()).isEqualByComparingTo("0");
        assertThat(item.status()).isEqualTo(StockStatus.OUT_OF_STOCK);
    }

    @Test
    void zeroOrNegativeQuantity_isRefused() {
        InventoryItem item = item();

        assertThatThrownBy(() -> item.registerEntry(BigDecimal.ZERO, bd("1"), DAY, null, "ana"))
                .isInstanceOf(InventoryRuleException.class);
        assertThatThrownBy(() -> item.registerEntry(bd("-1"), bd("1"), DAY, null, "ana"))
                .isInstanceOf(InventoryRuleException.class);
        assertThatThrownBy(() -> item.registerEntry(bd("1"), bd("-0.01"), DAY, null, "ana"))
                .isInstanceOf(InventoryRuleException.class);
    }

    @Test
    void anAdjustmentDown_leavesTheCountedBalance_atTheAverageCost() {
        InventoryItem item = item();
        item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana");

        StockMovement adjustment = item.adjustTo(bd("92.5"), "Perda por umidade", DAY, "ana");

        assertThat(item.getBalance()).isEqualByComparingTo("92.5");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.0000");
        assertThat(adjustment.getType()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(adjustment.getQuantity()).isEqualByComparingTo("-7.5");
        assertThat(adjustment.getNote()).isEqualTo("Perda por umidade");
    }

    @Test
    void anAdjustmentUp_addsTheDifference() {
        InventoryItem item = item();
        item.registerEntry(bd("10"), bd("2.00"), DAY, null, "ana");

        StockMovement adjustment = item.adjustTo(bd("12"), "Contagem", DAY, "ana");

        assertThat(adjustment.getQuantity()).isEqualByComparingTo("2");
        assertThat(item.getBalance()).isEqualByComparingTo("12");
    }

    @Test
    void anAdjustmentToTheSameBalance_orNegative_isRefused() {
        InventoryItem item = item();
        item.registerEntry(bd("10"), bd("2.00"), DAY, null, "ana");

        assertThatThrownBy(() -> item.adjustTo(bd("10"), "Contagem", DAY, "ana"))
                .isInstanceOfSatisfying(InventoryRuleException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(InventoryErrorCode.INVENTORY_ADJUSTMENT_NO_CHANGE));
        assertThatThrownBy(() -> item.adjustTo(bd("-1"), "Contagem", DAY, "ana"))
                .isInstanceOf(InventoryRuleException.class);
    }

    @Test
    void reversingAnOutput_returnsTheQuantityAtTheCostItLeft_andKeepsTheOriginal() {
        InventoryItem item = item();
        item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana");
        StockMovement output = movementWithId(item.registerOutput(bd("40"), DAY, 9L, 5L, "ana"), 77L);
        // chega uma compra mais cara antes do estorno: o custo médio já mudou
        item.registerEntry(bd("60"), bd("4.00"), DAY, null, "ana");

        StockMovement reversal = item.reverse(output, DAY, "ana");

        // 120 x 2,00 + 40 x 2,00 ... saldo 60 (a 2,00) + 60 (a 4,00) = 120 a 3,00; devolve 40 a 2,00
        assertThat(item.getBalance()).isEqualByComparingTo("160");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.7500"); // (120 x 3,00 + 40 x 2,00) / 160
        assertThat(reversal.getType()).isEqualTo(MovementType.REVERSAL);
        assertThat(reversal.getReversesMovementId()).isEqualTo(77L);
        assertThat(reversal.getQuantity()).isEqualByComparingTo("40");
        assertThat(reversal.getTotalCost()).isEqualByComparingTo(output.getTotalCost().negate());
        assertThat(reversal.getOperationId()).isEqualTo(9L);
    }

    @Test
    void onlyAnOutput_canBeReversed() {
        InventoryItem item = item();
        StockMovement entry = movementWithId(item.registerEntry(bd("10"), bd("2"), DAY, null, "ana"), 1L);

        assertThatThrownBy(() -> item.reverse(entry, DAY, "ana")).isInstanceOf(InventoryRuleException.class);
    }

    @Test
    void theBalance_isAlwaysTheSumOfTheMovements() {
        InventoryItem item = item();
        List<StockMovement> ledger = new ArrayList<>();
        ledger.add(item.registerEntry(bd("100.5"), bd("2.10"), DAY, null, "ana"));
        ledger.add(item.registerOutput(bd("30.25"), DAY, 1L, 1L, "ana"));
        ledger.add(item.registerEntry(bd("10"), bd("2.40"), DAY, null, "ana"));
        ledger.add(item.adjustTo(bd("70"), "Contagem", DAY, "ana"));
        ledger.add(item.registerOutput(bd("5.125"), DAY, 2L, 1L, "ana"));

        BigDecimal sum = ledger.stream().map(StockMovement::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(item.getBalance()).isEqualByComparingTo(sum);
    }

    @Test
    void theStatus_isWrittenAsOutOfStock_belowMinimumOrOk() {
        InventoryItem item = item();
        item.rename("Ureia 45%", InputCategory.FERTILIZER, bd("50"));
        assertThat(item.status()).isEqualTo(StockStatus.OUT_OF_STOCK);

        item.registerEntry(bd("49.999"), bd("1"), DAY, null, "ana");
        assertThat(item.status()).isEqualTo(StockStatus.BELOW_MINIMUM);

        item.registerEntry(bd("0.001"), bd("1"), DAY, null, "ana");
        assertThat(item.status()).isEqualTo(StockStatus.OK);
    }

    @Test
    void withoutAMinimum_aPositiveBalanceIsOk() {
        InventoryItem item = item();
        item.registerEntry(bd("1"), bd("1"), DAY, null, "ana");

        assertThat(item.status()).isEqualTo(StockStatus.OK);
    }

    @Test
    void theShortage_isWhatTheBalanceDoesNotCover() {
        InventoryItem item = item();
        item.registerEntry(bd("10"), bd("1"), DAY, null, "ana");

        assertThat(item.shortageFor(bd("12.5"))).isEqualByComparingTo("2.5");
        assertThat(item.shortageFor(bd("10"))).isEqualByComparingTo("0");
    }

    @Test
    void isValidEntry_requiresPositiveQuantityAndNonNegativeCost() {
        assertThat(InventoryItem.isValidEntry(bd("1"), bd("0"))).isTrue();
        assertThat(InventoryItem.isValidEntry(bd("0"), bd("1"))).isFalse();
        assertThat(InventoryItem.isValidEntry(bd("1"), bd("-0.01"))).isFalse();
        assertThat(InventoryItem.isValidEntry(null, bd("1"))).isFalse();
        assertThat(InventoryItem.isValidEntry(bd("1"), null)).isFalse();
    }

    @Test
    void isValidCount_acceptsZeroAndAbove() {
        assertThat(InventoryItem.isValidCount(bd("0"))).isTrue();
        assertThat(InventoryItem.isValidCount(bd("-1"))).isFalse();
        assertThat(InventoryItem.isValidCount(null)).isFalse();
    }

    @Test
    void cancelEntry_takesTheEntryOutAndRestoresTheAverageCostBeforeIt() {
        InventoryItem item = item();
        item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana");
        StockMovement entry = movementWithId(item.registerEntry(bd("300"), bd("3.00"), DAY, null, "ana"), 9L);

        StockMovement reversal = item.cancelEntry(entry, DAY, "ana");

        assertThat(item.getBalance()).isEqualByComparingTo("100");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.0000");
        assertThat(reversal.getType()).isEqualTo(MovementType.REVERSAL);
        assertThat(reversal.getQuantity()).isEqualByComparingTo("-300");
        assertThat(reversal.getTotalCost()).isEqualByComparingTo("-900.00");
        assertThat(reversal.getReversesMovementId()).isEqualTo(9L);
    }

    @Test
    void cancelEntry_refusesWhenTheBalanceNoLongerCoversTheEntry() {
        InventoryItem item = item();
        StockMovement entry = movementWithId(item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana"), 9L);
        item.registerOutput(bd("30"), DAY, 1L, 1L, "ana");

        assertThatThrownBy(() -> item.cancelEntry(entry, DAY, "ana")).isInstanceOf(InventoryRuleException.class)
                .extracting("errorCode").isEqualTo(InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK);
        assertThat(item.getBalance()).isEqualByComparingTo("70");
    }

    @Test
    void cancelEntry_refusesAMovementThatIsNotAnEntry() {
        InventoryItem item = item();
        item.registerEntry(bd("100"), bd("2.00"), DAY, null, "ana");
        StockMovement adjustment = movementWithId(item.adjustTo(bd("120"), "contagem", DAY, "ana"), 5L);

        assertThatThrownBy(() -> item.cancelEntry(adjustment, DAY, "ana")).isInstanceOf(InventoryRuleException.class);
    }

    private static StockMovement movementWithId(StockMovement movement, Long id) {
        return StockMovement.builder().id(id).itemId(movement.getItemId()).type(movement.getType())
                .quantity(movement.getQuantity()).unitCost(movement.getUnitCost()).totalCost(movement.getTotalCost())
                .occurredOn(movement.getOccurredOn()).operationId(movement.getOperationId())
                .cycleId(movement.getCycleId()).build();
    }

    @Test
    void deactivate_keepsTheMomentTheCallerGives_withoutReadingTheClock() {
        InventoryItem item = item();
        java.time.LocalDateTime at = java.time.LocalDateTime.of(2026, 11, 20, 10, 0);

        item.deactivate(at);

        assertThat(item.isActive()).isFalse();
        assertThat(item.getDeactivatedAt()).isEqualTo(at);
    }

    @Test
    void hasBalance_comparesTheValue_notTheScale() {
        InventoryItem item = item();
        item.registerEntry(bd("150"), bd("2"), DAY, null, "ana");

        assertThat(item.hasBalance(bd("150"))).isTrue();
        assertThat(item.hasBalance(bd("150.000"))).isTrue();
        assertThat(item.hasBalance(bd("149.999"))).isFalse();
        assertThat(item.hasBalance(null)).isFalse();
    }

    @Test
    void isValidEntryDate_acceptsTodayAndThePast_notTheFuture() {
        LocalDate today = LocalDate.of(2026, 11, 20);

        assertThat(InventoryItem.isValidEntryDate(today, today)).isTrue();
        assertThat(InventoryItem.isValidEntryDate(today.minusDays(40), today)).isTrue();
        assertThat(InventoryItem.isValidEntryDate(today.plusDays(1), today)).isFalse();
        assertThat(InventoryItem.isValidEntryDate(null, today)).isFalse();
    }
}
