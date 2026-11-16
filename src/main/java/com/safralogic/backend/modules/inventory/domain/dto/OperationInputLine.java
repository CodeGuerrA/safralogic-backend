package com.safralogic.backend.modules.inventory.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

/**
 * Uma linha de "insumos usados" da operação, com o que a tela precisa para mostrar o que vai baixar.
 *
 * @param balance  saldo de hoje do insumo
 * @param shortage o que falta para a baixa; zero quando o saldo cobre ou quando já baixou
 * @param unitCost custo unitário: o médio de hoje (estimativa) ou o que saiu de fato, se já baixou
 * @param cost     quantidade vezes o custo unitário, R$
 * @param consumed a baixa já aconteceu (a operação está finalizada)
 */
public record OperationInputLine(Long itemId, String itemName, InventoryUnit unit, BigDecimal quantity,
        BigDecimal balance, BigDecimal shortage, BigDecimal unitCost, BigDecimal cost, boolean consumed) {
}
