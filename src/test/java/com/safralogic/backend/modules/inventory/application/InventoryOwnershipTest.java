package com.safralogic.backend.modules.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.service.CancelStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.InventoryAccessGuard;
import com.safralogic.backend.modules.inventory.application.service.ListInventoryItemsService;
import com.safralogic.backend.modules.inventory.application.service.ListOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.ReplaceOperationInputsService;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemListPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.application.facade.LockedOperationFinder;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;

/**
 * O dono é conferido antes de qualquer leitura ou gravação do estoque: fazenda ou operação de outro usuário
 * respondem "não encontrada" (404), sem tocar no insumo (vault: security-fundamentals, autorização por objeto).
 */
@ExtendWith(MockitoExtension.class)
class InventoryOwnershipTest {

    @Mock private FarmModuleFacade farmFacade;
    @Mock private OwnedFieldFinder fieldFinder;
    @Mock private LockedOperationFinder operationFinder;
    @Mock private InventoryItemFindPort findPort;
    @Mock private InventoryItemSavePort savePort;
    @Mock private InventoryItemListPort listPort;
    @Mock private StockMovementPort movementPort;
    @Mock private OperationInputPort inputPort;

    private InventoryAccessGuard guard() {
        return new InventoryAccessGuard(farmFacade, fieldFinder, operationFinder);
    }

    private FarmNotFoundException farmNotFound() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 2L);
    }

    private OperationNotFoundException operationNotFound() {
        return new OperationNotFoundException(OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada", 9L);
    }

    @Test
    void creatingAnItemInSomeoneElsesFarm_isNotFound_andSavesNothing() {
        when(farmFacade.findFarmById(2L, "bia")).thenThrow(farmNotFound());
        CreateInventoryItemService service = new CreateInventoryItemService(guard(), findPort, savePort, movementPort);

        assertThatThrownBy(() -> service.execute(new CreateInventoryItemService.Request(2L, "Ureia",
                InputCategory.FERTILIZER, InventoryUnit.KG, null, null, null, "bia")))
                .isInstanceOf(FarmNotFoundException.class);
        verify(savePort, never()).save(any());
    }

    @Test
    void listingTheFarmOfSomeoneElse_isNotFound_andDoesNotQuery() {
        when(farmFacade.findFarmById(2L, "bia")).thenThrow(farmNotFound());
        ListInventoryItemsService service = new ListInventoryItemsService(guard(), listPort);

        assertThatThrownBy(() -> service.execute("bia", new ItemSearch(2L, null, false), PageRequest.of(0, 20)))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(listPort);
    }

    @Test
    void theInputsOfAnOperationOfSomeoneElse_areNotFound_forReadAndForWrite() {
        when(operationFinder.findOperationById(9L, "bia")).thenThrow(operationNotFound());
        when(operationFinder.findOperationByIdForUpdate(9L, "bia")).thenThrow(operationNotFound());
        ListOperationInputsService list = new ListOperationInputsService(guard(), inputPort, findPort, movementPort);
        ReplaceOperationInputsService replace = new ReplaceOperationInputsService(guard(), null, inputPort, list);

        assertThatThrownBy(() -> list.execute(9L, "bia")).isInstanceOf(OperationNotFoundException.class);
        assertThatThrownBy(() -> replace.execute(9L, List.of(), "bia")).isInstanceOf(OperationNotFoundException.class);
        verifyNoInteractions(inputPort);
    }

    @Test
    void theFarmOfTheOperation_comesFromItsField() {
        Operation operation = Operation.builder().id(9L).fieldId(7L).build();
        when(operationFinder.findOperationById(9L, "ana")).thenReturn(operation);
        when(fieldFinder.findFieldById(7L, "ana")).thenReturn(Field.builder().id(7L).farmId(2L).build());

        InventoryAccessGuard.OwnedOperation owned = guard().requireOwnedOperation(9L, "ana");

        assertThat(owned.farmId()).isEqualTo(2L);
        assertThat(owned.operation()).isSameAs(operation);
    }

    @Test
    void cancellingAPurchaseOfSomeoneElsesItem_isNotFound_andWritesNothing() {
        when(findPort.lockByIdAndUserId(7L, "bia")).thenReturn(java.util.Optional.empty());
        CancelStockEntryService service = new CancelStockEntryService(new FindInventoryItemService(findPort),
                savePort, movementPort, movementPort);

        assertThatThrownBy(() -> service.execute(7L, 11L, java.math.BigDecimal.TEN, "bia")).isInstanceOf(InventoryBusinessException.class);
        verify(savePort, never()).save(any());
        verify(movementPort, never()).save(any());
    }
}
