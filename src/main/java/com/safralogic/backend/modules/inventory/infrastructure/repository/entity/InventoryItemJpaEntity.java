package com.safralogic.backend.modules.inventory.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.Check;
import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

import jakarta.persistence.*;
import lombok.*;

/**
 * Insumo da fazenda. O saldo e o custo médio são o resumo do extrato; o CHECK do banco é a segunda defesa
 * de que o saldo nunca fica negativo (a primeira é a regra do domínio, sob o lock da linha).
 *
 * <p>
 * {@code farm_id} é só o número, sem chave estrangeira: o estoque não importa a entidade de outro módulo.
 */
@Entity
@Table(schema = "inventory", name = "inventory_items", indexes = {
        @Index(name = "idx_inventory_items_user_farm", columnList = "user_id, farm_id, active")
})
@Check(name = "ck_inventory_items_balance_not_negative", constraints = "balance >= 0")
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItemJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private InputCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InventoryUnit unit;

    @Column(name = "minimum_balance", precision = 14, scale = 3)
    private BigDecimal minimumBalance;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal balance;

    @Column(name = "average_cost", nullable = false, precision = 14, scale = 4)
    private BigDecimal averageCost;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = nowDateTime();
    }
}
