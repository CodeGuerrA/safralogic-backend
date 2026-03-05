package com.safralogic.backend.modules.operation.infrastructure.repository.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.persistence.*;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import lombok.*;

/**
 * Entidade JPA de Operação.
 */
@Entity
@Table(name = "operations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "field_id", nullable = false)
    private FieldJpaEntity field;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OperationType type;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private LocalTime time;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal area;

    @Column(length = 255)
    private String equipment;

    @Column(length = 255)
    private String operator;

    @Column(name = "product_description", columnDefinition = "TEXT")
    private String productDescription;

    @Column(length = 255)
    private String dosage;

    @Column(name = "crop_variety", length = 255)
    private String cropVariety;

    @Column(name = "estimated_yield", precision = 10, scale = 2)
    private BigDecimal estimatedYield;

    @Column(name = "grain_moisture", precision = 5, scale = 2)
    private BigDecimal grainMoisture;

    @Column(length = 255)
    private String destination;
}
