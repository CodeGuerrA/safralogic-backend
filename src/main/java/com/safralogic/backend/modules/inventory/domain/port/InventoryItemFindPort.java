package com.safralogic.backend.modules.inventory.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;

/** Busca do insumo sempre restrita ao dono: de outro usuário, não existe. */
public interface InventoryItemFindPort {

    Optional<InventoryItem> findByIdAndUserId(Long id, String userId);

    /**
     * Como a busca comum, travando a linha até o fim da transação: toda mudança de saldo, de custo médio ou de
     * cadastro lê por aqui, para duas gravações ao mesmo tempo não perderem uma à outra. Chamar dentro de uma
     * transação; ao travar vários insumos, travar em ordem crescente de id.
     */
    Optional<InventoryItem> lockByIdAndUserId(Long id, String userId);

    boolean existsActiveByFarmIdAndNameIgnoreCase(Long farmId, String name, Long exceptItemId);
}
