package com.safralogic.backend.modules.field.infrastructure.repository.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'fields' (talhões) no banco de dados.
 *
 * SOFT DELETE: O campo active restringe as buscas SQL.
 * MODULARIZAÇÃO: Referência por ID para simular foreign key limitando o bounded
 * context de Farm.
 */
@Entity
@Table(name = "fields")
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "identification", nullable = false)
    private String identification;

    @Column(name = "area", nullable = false, precision = 12, scale = 4)
    private BigDecimal area;

    @Column(name = "current_crop")
    private String currentCrop;

    @Column(name = "soil_type")
    private String soilType;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
