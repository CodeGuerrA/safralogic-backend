package com.safralogic.backend.modules.inventory.infrastructure.repository.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.*;

/** Insumo previsto ou gasto numa operação; um insumo aparece uma vez por operação. */
@Entity
@Table(schema = "inventory", name = "operation_inputs", indexes = {
        @Index(name = "idx_operation_inputs_item", columnList = "item_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_operation_inputs_operation_item", columnNames = { "operation_id", "item_id" })
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationInputJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operation_id", nullable = false)
    private Long operationId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "output_movement_id")
    private Long outputMovementId;
}
