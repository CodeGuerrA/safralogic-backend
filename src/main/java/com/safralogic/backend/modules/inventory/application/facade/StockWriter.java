package com.safralogic.backend.modules.inventory.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.safralogic.backend.modules.inventory.domain.dto.StockChange;

/** Papel de quem lança compra e ajuste no estoque e cancela a compra (hoje, o assistente); confere o dono em cada chamada. */
public interface StockWriter {

    /** Compra: soma ao saldo e refaz o custo médio. */
    StockChange registerStockEntry(Long itemId, BigDecimal quantity, BigDecimal unitCost, LocalDate date, String note,
            String userId);

    /**
     * Contagem: leva o saldo ao valor contado, com o motivo. Só grava se, com o insumo travado, o saldo é o
     * {@code expectedBalance} que quem pede viu; senão, {@code INVENTORY_BALANCE_CHANGED} (409) e nada é gravado.
     */
    StockChange adjustStockBalance(Long itemId, BigDecimal countedBalance, BigDecimal expectedBalance, String reason,
            String userId);

    /**
     * Cancela uma compra (o Desfazer): tira o que ela somou e devolve o custo médio; recusa se o saldo já não cobre.
     * Só vale se, com o insumo travado, o saldo é o {@code expectedBalance} que a compra deixou.
     */
    StockChange cancelStockEntry(Long itemId, Long entryMovementId, BigDecimal expectedBalance, String userId);
}
