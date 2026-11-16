package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Cadastra o insumo no depósito de uma fazenda do usuário. O saldo inicial, quando vem, entra como uma compra
 * no extrato: o saldo é sempre a soma dos lançamentos, nunca um número digitado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateInventoryItemService {

    private final InventoryAccessGuard accessGuard;
    private final InventoryItemFindPort findPort;
    private final InventoryItemSavePort savePort;
    private final StockMovementPort movementPort;

    public record Request(Long farmId, String name, InputCategory category, InventoryUnit unit,
            BigDecimal minimumBalance, BigDecimal initialQuantity, BigDecimal initialUnitCost, String userId) {
    }

    @Transactional
    public InventoryItem execute(Request request) {
        accessGuard.requireOwnedFarm(request.farmId(), request.userId());
        boolean hasQuantity = request.initialQuantity() != null && request.initialQuantity().signum() > 0;
        boolean hasCost = request.initialUnitCost() != null;
        if (hasQuantity != hasCost) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_INITIAL_STOCK_INCOMPLETE,
                    "Saldo inicial exige quantidade e preço unitário juntos");
        }
        String name = request.name().trim();
        if (findPort.existsActiveByFarmIdAndNameIgnoreCase(request.farmId(), name, null)) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_ITEM_NAME_TAKEN,
                    "Já existe insumo com este nome na fazenda: " + name);
        }

        InventoryItem item = savePort.save(InventoryItem.builder().farmId(request.farmId()).userId(request.userId())
                .name(name).category(request.category()).unit(request.unit()).build());
        item.rename(name, request.category(), request.minimumBalance());
        if (hasQuantity) {
            movementPort.save(item.registerEntry(request.initialQuantity(), request.initialUnitCost(), nowDate(),
                    "Saldo inicial", request.userId()));
        }
        InventoryItem saved = savePort.save(item);
        log.info("Insumo cadastrado: id={}, farmId={}", saved.getId(), saved.getFarmId());
        return saved;
    }
}
