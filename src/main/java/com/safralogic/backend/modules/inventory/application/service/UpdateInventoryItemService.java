package com.safralogic.backend.modules.inventory.application.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;

import lombok.RequiredArgsConstructor;

/**
 * Muda nome, grupo e estoque mínimo. Lê com a linha travada: gravar o insumo inteiro a partir de uma leitura
 * antiga apagaria uma baixa que acontecesse no meio. A unidade não muda, porque o saldo está nela.
 */
@Service
@RequiredArgsConstructor
public class UpdateInventoryItemService {

    private final FindInventoryItemService findService;
    private final InventoryItemFindPort findPort;
    private final InventoryItemSavePort savePort;

    public record Request(Long id, String name, InputCategory category, BigDecimal minimumBalance, String userId) {
    }

    @Transactional
    public InventoryItem execute(Request request) {
        InventoryItem item = findService.executeForUpdate(request.id(), request.userId());
        String name = request.name().trim();
        if (findPort.existsActiveByFarmIdAndNameIgnoreCase(item.getFarmId(), name, item.getId())) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_ITEM_NAME_TAKEN,
                    "Já existe insumo com este nome na fazenda: " + name);
        }
        item.rename(name, request.category(), request.minimumBalance());
        return savePort.save(item);
    }
}
