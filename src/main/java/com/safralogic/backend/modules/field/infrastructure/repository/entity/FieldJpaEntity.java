package com.safralogic.backend.modules.field.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'fields' (talhões) no banco de dados.
 *
 * SOFT DELETE: O campo active restringe as buscas SQL.
 *
 * ÍNDICES:
 * O PostgreSQL NÃO cria índice automático em colunas de FK — apenas na PK
 * referenciada. Sem o índice em farm_id, qualquer busca de talhões por fazenda
 * (FieldRepository.findAllByFarmId, findByIdAndFarmId) faria um Sequential Scan
 * completo da tabela, lendo todos os talhões para encontrar os de uma fazenda.
 * O índice abaixo resolve isso, reduzindo o custo de O(n) para O(log n).
 */
@Entity
@Table(name = "fields", indexes = {
        @Index(name = "idx_fields_farm_id_active", columnList = "farm_id, active")
})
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id", nullable = false)
    private FarmJpaEntity farm;

    @Builder.Default
    @OneToMany(mappedBy = "field", fetch = FetchType.LAZY)
    private List<OperationJpaEntity> operations = new ArrayList<>();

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

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = nowDateTime();
    }
}
