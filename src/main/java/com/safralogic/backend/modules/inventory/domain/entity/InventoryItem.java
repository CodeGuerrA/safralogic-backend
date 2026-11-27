package com.safralogic.backend.modules.inventory.domain.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.enums.StockStatus;
import com.safralogic.backend.modules.inventory.domain.exception.InventoryRuleException;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Insumo no depósito de uma fazenda, com o saldo e o custo médio de hoje.
 *
 * <p>
 * O saldo e o custo médio são o resumo do extrato: cada método que os muda devolve o {@link StockMovement}
 * que o justifica, e quem grava salva os dois juntos. Custo médio móvel (média ponderada a cada entrada,
 * CPC 16): a entrada recalcula a média, a saída gasta ao custo médio do momento sem alterá-la.
 *
 * <p>
 * Quantidades com 3 casas, custo unitário com 4 e valores em R$ com 2, arredondados meio para o par, como
 * no resto do sistema. A regra de que o saldo nunca fica negativo mora aqui e, de novo, no banco.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItem {

    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
    private static final int QUANTITY_SCALE = 3;
    private static final int COST_SCALE = 4;
    private static final int MONEY_SCALE = 2;

    private Long id;
    private Long farmId;
    private String userId;
    private String name;
    private InputCategory category;
    private InventoryUnit unit;

    /** Abaixo dele a tela avisa; nulo quando a pessoa não definiu. */
    private BigDecimal minimumBalance;

    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO.setScale(QUANTITY_SCALE);

    @Builder.Default
    private BigDecimal averageCost = BigDecimal.ZERO.setScale(COST_SCALE);

    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    public void rename(String name, InputCategory category, BigDecimal minimumBalance) {
        this.name = name;
        this.category = category;
        this.minimumBalance = minimumBalance == null ? null : scaleQuantity(minimumBalance);
    }

    public void deactivate(LocalDateTime at) {
        this.active = false;
        this.deactivatedAt = at;
    }

    /** O saldo é exatamente este (mesmo valor, qualquer escala): quem desfaz um lançamento só o faz sobre o saldo que ele deixou. */
    public boolean hasBalance(BigDecimal expected) {
        return expected != null && balance.compareTo(expected) == 0;
    }

    public boolean covers(BigDecimal quantity) {
        return balance.compareTo(quantity) >= 0;
    }

    /** O que falta para cobrir a quantidade pedida; zero quando o saldo cobre. */
    public BigDecimal shortageFor(BigDecimal quantity) {
        BigDecimal shortage = scaleQuantity(quantity).subtract(balance);
        return shortage.signum() > 0 ? shortage : BigDecimal.ZERO.setScale(QUANTITY_SCALE);
    }

    public BigDecimal stockValue() {
        return balance.multiply(averageCost).setScale(MONEY_SCALE, ROUNDING);
    }

    public StockStatus status() {
        if (balance.signum() == 0) {
            return StockStatus.OUT_OF_STOCK;
        }
        if (minimumBalance != null && balance.compareTo(minimumBalance) < 0) {
            return StockStatus.BELOW_MINIMUM;
        }
        return StockStatus.OK;
    }

    /** Compra: soma ao saldo e recalcula o custo médio ponderado. */
    public StockMovement registerEntry(BigDecimal quantity, BigDecimal unitCost, LocalDate date, String note,
            String createdBy) {
        BigDecimal qty = requirePositive(quantity);
        BigDecimal cost = requireCost(unitCost);
        absorb(qty, cost);
        return movement(MovementType.ENTRY, qty, cost, date, createdBy).note(note).build();
    }

    /** Gasto numa operação: subtrai ao custo médio de agora. O saldo não cobrir é recusado. */
    public StockMovement registerOutput(BigDecimal quantity, LocalDate date, Long operationId, Long cycleId,
            String createdBy) {
        BigDecimal qty = requirePositive(quantity);
        if (!covers(qty)) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK,
                    "Saldo insuficiente de " + name + ": saldo " + balance + ", pedido " + qty);
        }
        BigDecimal unitCost = averageCost;
        this.balance = balance.subtract(qty);
        return movement(MovementType.OUTPUT, qty.negate(), unitCost, date, createdBy)
                .operationId(operationId).cycleId(cycleId).build();
    }

    /**
     * Contagem do estoque: leva o saldo ao valor contado. A diferença entra ou sai ao custo médio, que não
     * muda. Contagem igual ao saldo não tem o que lançar.
     */
    public StockMovement adjustTo(BigDecimal countedBalance, String reason, LocalDate date, String createdBy) {
        if (!isValidCount(countedBalance)) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INVALID_QUANTITY,
                    "O saldo contado não pode ser negativo");
        }
        BigDecimal counted = scaleQuantity(countedBalance);
        BigDecimal delta = counted.subtract(balance);
        if (delta.signum() == 0) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_ADJUSTMENT_NO_CHANGE,
                    "O saldo contado é igual ao saldo atual");
        }
        this.balance = counted;
        return movement(MovementType.ADJUSTMENT, delta, averageCost, date, createdBy).note(reason).build();
    }

    /**
     * Desfaz uma saída: a quantidade volta ao custo em que saiu, e o custo médio é recalculado como numa
     * entrada. O lançamento original fica intacto no extrato.
     */
    public StockMovement reverse(StockMovement output, LocalDate date, String createdBy) {
        if (output.getType() != MovementType.OUTPUT) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INVALID_QUANTITY,
                    "Só uma saída pode ser estornada");
        }
        BigDecimal qty = output.getQuantity().negate();
        absorb(qty, output.getUnitCost());
        return StockMovement.builder().itemId(id).type(MovementType.REVERSAL).quantity(qty)
                .unitCost(output.getUnitCost()).totalCost(output.getTotalCost().negate())
                .occurredOn(date).operationId(output.getOperationId()).cycleId(output.getCycleId())
                .reversesMovementId(output.getId()).createdBy(createdBy).build();
    }

    /**
     * A compra é válida: quantidade maior que zero e preço de 0 para cima. É a fonte única da regra: o
     * {@link #registerEntry} a aplica (pelos mesmos predicados) e quem confere antes de propor chama este método.
     */
    public static boolean isValidEntry(BigDecimal quantity, BigDecimal unitCost) {
        return isPositiveQuantity(quantity) && isValidUnitCost(unitCost);
    }

    /** O saldo contado é válido: 0 ou mais. É a regra que o {@link #adjustTo} aplica. */
    public static boolean isValidCount(BigDecimal countedBalance) {
        return countedBalance != null && countedBalance.signum() >= 0;
    }

    /** A data da compra é válida: existe e não é futura em relação a {@code today} (o relógio é da borda, não do domínio). */
    public static boolean isValidEntryDate(LocalDate date, LocalDate today) {
        return date != null && !date.isAfter(today);
    }

    private static boolean isPositiveQuantity(BigDecimal quantity) {
        return quantity != null && quantity.signum() > 0;
    }

    private static boolean isValidUnitCost(BigDecimal unitCost) {
        return unitCost != null && unitCost.signum() >= 0;
    }

    /**
     * Cancela uma compra: tira do saldo o que ela somou e refaz o custo médio de antes dela. Só vale se o saldo
     * ainda cobre a compra (nada foi gasto dela). A compra original fica no extrato, com o estorno ao lado.
     */
    public StockMovement cancelEntry(StockMovement entry, LocalDate date, String createdBy) {
        if (entry.getType() != MovementType.ENTRY) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INVALID_QUANTITY,
                    "Só uma compra pode ser cancelada");
        }
        BigDecimal qty = entry.getQuantity();
        if (!covers(qty)) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK,
                    "Saldo insuficiente de " + name + " para cancelar a compra: saldo " + balance + ", compra " + qty);
        }
        BigDecimal remaining = balance.subtract(qty);
        if (remaining.signum() > 0) {
            BigDecimal weighted = balance.multiply(averageCost).subtract(qty.multiply(entry.getUnitCost()));
            this.averageCost = weighted.signum() <= 0 ? BigDecimal.ZERO.setScale(COST_SCALE)
                    : weighted.divide(remaining, COST_SCALE, ROUNDING);
        }
        this.balance = remaining;
        return StockMovement.builder().itemId(id).type(MovementType.REVERSAL).quantity(qty.negate())
                .unitCost(entry.getUnitCost()).totalCost(entry.getTotalCost().negate()).occurredOn(date)
                .reversesMovementId(entry.getId()).note("Compra cancelada").createdBy(createdBy).build();
    }

    /** Média ponderada: (saldo x média + entrada x custo) / novo saldo; saldo zerado adota o custo da entrada. */
    private void absorb(BigDecimal quantity, BigDecimal unitCost) {
        BigDecimal newBalance = balance.add(quantity);
        if (balance.signum() == 0) {
            this.averageCost = unitCost.setScale(COST_SCALE, ROUNDING);
        } else {
            BigDecimal weighted = balance.multiply(averageCost).add(quantity.multiply(unitCost));
            this.averageCost = weighted.divide(newBalance, COST_SCALE, ROUNDING);
        }
        this.balance = newBalance;
    }

    private StockMovement.StockMovementBuilder movement(MovementType type, BigDecimal signedQuantity,
            BigDecimal unitCost, LocalDate date, String createdBy) {
        BigDecimal cost = unitCost.setScale(COST_SCALE, ROUNDING);
        return StockMovement.builder().itemId(id).type(type).quantity(signedQuantity).unitCost(cost)
                .totalCost(signedQuantity.multiply(cost).setScale(MONEY_SCALE, ROUNDING))
                .occurredOn(date).createdBy(createdBy);
    }

    private static BigDecimal requirePositive(BigDecimal quantity) {
        if (!isPositiveQuantity(quantity)) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INVALID_QUANTITY,
                    "A quantidade deve ser maior que zero");
        }
        return scaleQuantity(quantity);
    }

    private static BigDecimal requireCost(BigDecimal unitCost) {
        if (!isValidUnitCost(unitCost)) {
            throw new InventoryRuleException(InventoryErrorCode.INVENTORY_INVALID_COST,
                    "O preço unitário não pode ser negativo");
        }
        return unitCost.setScale(COST_SCALE, ROUNDING);
    }

    private static BigDecimal scaleQuantity(BigDecimal quantity) {
        return quantity.setScale(QUANTITY_SCALE, ROUNDING);
    }
}
