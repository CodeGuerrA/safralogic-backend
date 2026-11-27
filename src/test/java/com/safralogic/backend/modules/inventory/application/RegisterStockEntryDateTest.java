package com.safralogic.backend.modules.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.RegisterStockEntryService;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.shared.util.BrazilDateTime;

/** A data da compra não pode ser futura: a regra vale no caso de uso, por onde passam a API e o assistente. */
@ExtendWith(MockitoExtension.class)
class RegisterStockEntryDateTest {

    @Mock private FindInventoryItemService findService;
    @Mock private InventoryItemSavePort savePort;
    @Mock private StockMovementPort movementPort;

    private RegisterStockEntryService service() {
        return new RegisterStockEntryService(findService, savePort, movementPort);
    }

    @Test
    void aFutureDate_isRefused_beforeTouchingTheItem() {
        LocalDate tomorrow = BrazilDateTime.nowDate().plusDays(1);

        assertThatThrownBy(() -> service().execute(new RegisterStockEntryService.Request(7L, BigDecimal.TEN,
                BigDecimal.ONE, tomorrow, null, "ana")))
                .isInstanceOfSatisfying(InventoryBusinessException.class,
                        e -> assertThat(e.getInventoryErrorCode()).isEqualTo(InventoryErrorCode.INVENTORY_FUTURE_DATE));
        verifyNoInteractions(findService, savePort, movementPort);
    }

    @Test
    void today_isAccepted() {
        InventoryItem item = InventoryItem.builder().id(7L).userId("ana").name("Ureia").build();
        when(findService.executeForUpdate(7L, "ana")).thenReturn(item);
        when(movementPort.save(any())).thenAnswer(call -> call.getArgument(0));

        service().execute(new RegisterStockEntryService.Request(7L, BigDecimal.TEN, BigDecimal.ONE,
                BrazilDateTime.nowDate(), null, "ana"));

        verify(savePort).save(item);
        verify(movementPort, never()).findById(any());
    }
}
