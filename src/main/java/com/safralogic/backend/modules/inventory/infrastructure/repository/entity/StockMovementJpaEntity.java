package com.safralogic.backend.modules.inventory.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.inventory.domain.enums.MovementType;

import jakarta.persistence.*;
import lombok.*;

/**
 * Lançamento do extrato. Nenhuma coluna é atualizável: o razão só cresce. A saída estornada tem no máximo um
 * estorno (a unicidade de {@code reverses_movement_id}; nulos não colidem).
 */
@Entity
@Table(schema = "inventory", name = "stock_movements", indexes = {
        @Index(name = "idx_stock_movements_item_date", columnList = "item_id, occurred_on, id"),
        @Index(name = "idx_stock_movements_cycle", columnList = "cycle_id, type")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_stock_movements_reverses", columnNames = "reverses_movement_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockMovementJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, updatable = false)
    private Long itemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private MovementType type;

    @Column(nullable = false, precision = 14, scale = 3, updatable = false)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 14, scale = 4, updatable = false)
    private BigDecimal unitCost;

    @Column(name = "total_cost", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal totalCost;

    @Column(name = "occurred_on", nullable = false, updatable = false)
    private LocalDate occurredOn;

    @Column(name = "operation_id", updatable = false)
    private Long operationId;

    @Column(name = "cycle_id", updatable = false)
    private Long cycleId;

    @Column(name = "reverses_movement_id", updatable = false)
    private Long reversesMovementId;

    @Column(length = 255, updatable = false)
    private String note;

    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
    }
}
