package com.safralogic.backend.modules.inventory.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.inventory.application.service.AdjustStockService;
import com.safralogic.backend.modules.inventory.application.service.CancelStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.RegisterStockEntryService;
import com.safralogic.backend.modules.inventory.domain.dto.StockChange;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

class InventoryAssistantWriterTest {

    private static final String USER = "user-1";
    private static final Long ITEM = 7L;

    private final RegisterStockEntryService entryService = mock(RegisterStockEntryService.class);
    private final AdjustStockService adjustService = mock(AdjustStockService.class);
    private final CancelStockEntryService cancelService = mock(CancelStockEntryService.class);
    private final FindInventoryItemService findService = mock(FindInventoryItemService.class);
    private final InventoryAssistantWriter writer = new InventoryAssistantWriter(entryService, adjustService,
            cancelService, findService);

    private void balanceAfterIs(String balance) {
        when(findService.execute(ITEM, USER))
                .thenReturn(InventoryItem.builder().id(ITEM).balance(new BigDecimal(balance)).build());
    }

    private static StockMovement movement(long id, String quantity, String unitCost) {
        return StockMovement.builder().id(id).itemId(ITEM).quantity(new BigDecimal(quantity))
                .unitCost(new BigDecimal(unitCost)).build();
    }

    @Test
    void registerStockEntry_usesTheSameUseCaseAsTheApiAndReturnsTheBalanceBeforeAndAfter() {
        LocalDate date = LocalDate.of(2026, 11, 20);
        when(entryService.execute(new RegisterStockEntryService.Request(ITEM, new BigDecimal("50"),
                new BigDecimal("3.5"), date, "compra", USER))).thenReturn(movement(11, "50", "3.5"));
        balanceAfterIs("170");

        StockChange change = writer.registerStockEntry(ITEM, new BigDecimal("50"), new BigDecimal("3.5"), date,
                "compra", USER);

        assertThat(change.movementId()).isEqualTo(11L);
        assertThat(change.balanceBefore()).isEqualByComparingTo("120");
        assertThat(change.balanceAfter()).isEqualByComparingTo("170");
    }

    @Test
    void adjustStockBalance_carriesTheBalanceTheAssistantSawToTheUseCase() {
        when(adjustService.execute(new AdjustStockService.Request(ITEM, new BigDecimal("90"), new BigDecimal("120"),
                "contagem", USER))).thenReturn(movement(12, "-30", "3.5"));
        balanceAfterIs("90");

        StockChange change = writer.adjustStockBalance(ITEM, new BigDecimal("90"), new BigDecimal("120"), "contagem",
                USER);

        assertThat(change.balanceBefore()).isEqualByComparingTo("120");
        assertThat(change.balanceAfter()).isEqualByComparingTo("90");
    }

    @Test
    void cancelStockEntry_passesTheExpectedBalanceSoTheUseCaseCanRefuseAChangedStock() {
        when(cancelService.execute(ITEM, 11L, new BigDecimal("170"), USER)).thenReturn(movement(13, "-50", "3.5"));
        balanceAfterIs("120");

        StockChange change = writer.cancelStockEntry(ITEM, 11L, new BigDecimal("170"), USER);

        verify(cancelService).execute(ITEM, 11L, new BigDecimal("170"), USER);
        assertThat(change.balanceAfter()).isEqualByComparingTo("120");
        assertThat(change.balanceBefore()).isEqualByComparingTo("170");
    }

    @Test
    void everyWrite_readsTheBalanceOfTheCallersItem() {
        when(entryService.execute(org.mockito.ArgumentMatchers.any(RegisterStockEntryService.Request.class)))
                .thenReturn(movement(11, "5", "1"));
        balanceAfterIs("5");

        writer.registerStockEntry(ITEM, BigDecimal.ONE, BigDecimal.ONE, LocalDate.of(2026, 11, 20), null, USER);

        ArgumentCaptor<Long> item = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(findService).execute(item.capture(), user.capture());
        assertThat(item.getValue()).isEqualTo(ITEM);
        assertThat(user.getValue()).isEqualTo(USER);
    }
}
