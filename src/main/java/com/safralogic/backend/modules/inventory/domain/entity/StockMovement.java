package com.safralogic.backend.modules.inventory.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.inventory.domain.enums.MovementType;

import lombok.Builder;
import lombok.Getter;

/**
 * Lançamento do extrato. Nasce uma vez e nunca é editado nem apagado: corrigir é lançar outro (estorno ou
 * ajuste). O saldo do insumo é a soma das quantidades, que levam sinal (saída negativa).
 *
 * <p>
 * {@code totalCost} também leva sinal e vale a quantidade vezes o custo unitário; a saída da operação e o
 * estorno dela são, por isso, a conta do custo de insumo da safra: a soma dos dois, com o sinal trocado.
 */
@Getter
@Builder
public class StockMovement {

    private Long id;
    private Long itemId;
    private MovementType type;

    /** Com sinal: entrada e estorno somam, saída subtrai, ajuste vai para os dois lados. */
    private BigDecimal quantity;

    /** Custo de cada unidade neste lançamento: o preço da compra (entrada) ou o custo médio do momento (saída). */
    private BigDecimal unitCost;

    private BigDecimal totalCost;
    private LocalDate occurredOn;

    /** Só nas saídas e nos estornos: a operação que gastou o insumo e a safra dela. */
    private Long operationId;
    private Long cycleId;

    /** Só no estorno: a saída que ele desfaz. Cada saída é estornada no máximo uma vez. */
    private Long reversesMovementId;

    /** Motivo do ajuste ou observação da compra. */
    private String note;

    private String createdBy;
    private LocalDateTime createdAt;
}
