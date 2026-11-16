package com.safralogic.backend.modules.inventory.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;

import lombok.RequiredArgsConstructor;

/** Busca o insumo do usuário; o de outro usuário é "não encontrado". */
@Service
@RequiredArgsConstructor
public class FindInventoryItemService {

    private final InventoryItemFindPort findPort;

    public InventoryItem execute(Long id, String userId) {
        return findPort.findByIdAndUserId(id, userId).orElseThrow(() -> notFound(id));
    }

    /** Para quem vai mudar o insumo: trava a linha. Chamar dentro de uma transação. */
    public InventoryItem executeForUpdate(Long id, String userId) {
        return findPort.lockByIdAndUserId(id, userId).orElseThrow(() -> notFound(id));
    }

    private InventoryBusinessException notFound(Long id) {
        return new InventoryBusinessException(InventoryErrorCode.INVENTORY_ITEM_NOT_FOUND,
                "Insumo não encontrado: id=" + id);
    }
}
