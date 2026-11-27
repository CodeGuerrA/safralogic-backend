package com.safralogic.backend.modules.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.service.AdjustStockService;
import com.safralogic.backend.modules.inventory.application.service.CancelStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementFindPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementSavePort;

/**
 * O Desfazer do assistente confere o saldo sobre a linha que o próprio caso de uso trava: a primeira operação é a
 * leitura com trava (SELECT ... FOR UPDATE) e a conferência roda nela, dentro da mesma transação. Conferir numa leitura
 * solta e travar depois deixaria uma janela em que outro lançamento entra e o Desfazer o apagaria.
 */
@ExtendWith(MockitoExtension.class)
class StockBalanceUnderLockTest {

    private static final String USER = "ana";

    @Mock private FindInventoryItemService findService;
    @Mock private InventoryItemSavePort savePort;
    @Mock private StockMovementFindPort movementFinder;
    @Mock private StockMovementSavePort movementSaver;
    @Mock private StockMovementPort movementPort;

    @BeforeEach
    void setUp() {
        lenient().when(movementPort.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static InventoryItem itemWithBalance(String balance) {
        return InventoryItem.builder().id(7L).farmId(2L).userId(USER).name("Glifosato").balance(bd(balance))
                .averageCost(bd("30.0000")).build();
    }

    // ---------- ajuste (o Confirmar e o Desfazer do ajuste) ----------

    @Test
    void adjust_locksTheItemFirst_checksTheExpectedBalanceOnThatRow_thenSaves() {
        AdjustStockService service = new AdjustStockService(findService, savePort, movementPort);
        when(findService.executeForUpdate(7L, USER)).thenReturn(itemWithBalance("100.000"));

        service.execute(new AdjustStockService.Request(7L, bd("80"), bd("100"), "contagem", USER));

        InOrder order = inOrder(findService, savePort);
        order.verify(findService).executeForUpdate(7L, USER);
        order.verify(savePort).save(any());
        verify(findService, never()).execute(any(), any());
    }

    @Test
    void adjust_whenTheLockedBalanceIsNotTheExpectedOne_refusesAndSavesNothing() {
        AdjustStockService service = new AdjustStockService(findService, savePort, movementPort);
        when(findService.executeForUpdate(7L, USER)).thenReturn(itemWithBalance("90.000"));

        assertThatThrownBy(() -> service
                .execute(new AdjustStockService.Request(7L, bd("100"), bd("80"), "Desfeito", USER)))
                .isInstanceOfSatisfying(InventoryBusinessException.class,
                        e -> assertThat(e.getInventoryErrorCode()).isEqualTo(InventoryErrorCode.INVENTORY_BALANCE_CHANGED));
        verify(findService, never()).execute(any(), any());
        verify(savePort, never()).save(any());
    }

    @Test
    void adjust_withoutAnExpectedBalance_keepsTheOldBehaviour() {
        AdjustStockService service = new AdjustStockService(findService, savePort, movementPort);
        when(findService.executeForUpdate(7L, USER)).thenReturn(itemWithBalance("90.000"));

        service.execute(new AdjustStockService.Request(7L, bd("100"), "contagem", USER));

        verify(savePort).save(any());
    }

    // ---------- cancelamento de compra (o Desfazer da compra) ----------

    @Test
    void cancel_locksTheItemFirst_andOnlyThenReadsTheEntry() {
        CancelStockEntryService service = new CancelStockEntryService(findService, savePort, movementFinder, movementSaver);
        InventoryItem item = itemWithBalance("150.000");
        when(findService.executeForUpdate(7L, USER)).thenReturn(item);
        when(movementFinder.findById(11L)).thenReturn(Optional.of(StockMovement.builder().id(11L).itemId(7L)
                .type(MovementType.ENTRY).quantity(bd("50.000")).unitCost(bd("38.5000")).totalCost(bd("1925.00")).build()));
        when(movementSaver.save(any())).thenAnswer(call -> call.getArgument(0));

        service.execute(7L, 11L, bd("150"), USER);

        InOrder order = inOrder(findService, movementFinder, savePort);
        order.verify(findService).executeForUpdate(7L, USER);
        order.verify(movementFinder).findById(11L);
        order.verify(savePort).save(item);
        verify(findService, never()).execute(any(), any());
        assertThat(item.getBalance()).isEqualByComparingTo("100");
    }

    @Test
    void cancel_whenTheLockedBalanceIsNotTheExpectedOne_refusesBeforeTouchingTheExtract() {
        CancelStockEntryService service = new CancelStockEntryService(findService, savePort, movementFinder, movementSaver);
        when(findService.executeForUpdate(7L, USER)).thenReturn(itemWithBalance("120.000"));

        assertThatThrownBy(() -> service.execute(7L, 11L, bd("150"), USER))
                .isInstanceOfSatisfying(InventoryBusinessException.class,
                        e -> assertThat(e.getInventoryErrorCode()).isEqualTo(InventoryErrorCode.INVENTORY_BALANCE_CHANGED));
        verifyNoMoreInteractions(movementFinder, movementSaver, savePort);
    }
}
