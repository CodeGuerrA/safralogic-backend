package com.safralogic.backend.modules.inventory.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

/**
 * O que um lançamento mudou no insumo: o lançamento, o saldo antes e o saldo depois. O assistente guarda o saldo
 * depois para só desfazer se ninguém mexeu no estoque desde então.
 */
public record StockChange(Long movementId, BigDecimal quantity, BigDecimal unitCost, BigDecimal balanceBefore,
        BigDecimal balanceAfter) {

    /** O lançamento já gravado e o saldo do insumo depois dele; o saldo antes é o de depois menos o lançamento (com sinal). */
    public static StockChange of(StockMovement movement, BigDecimal balanceAfter) {
        return new StockChange(movement.getId(), movement.getQuantity(), movement.getUnitCost(),
                balanceAfter.subtract(movement.getQuantity()), balanceAfter);
    }
}
