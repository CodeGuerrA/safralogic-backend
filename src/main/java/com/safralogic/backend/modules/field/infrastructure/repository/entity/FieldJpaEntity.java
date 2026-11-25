package com.safralogic.backend.modules.field.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.shared.sync.ChangeTracked;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'fields' (talhões) no banco de dados.
 *
 * SOFT DELETE: O campo active restringe as buscas SQL.
 *
 * ÍNDICES:
 * O PostgreSQL NÃO cria índice automático em colunas de FK — apenas na PK
 * referenciada. Sem o índice em farm_id, qualquer busca de talhões por fazenda
 * (FieldRepository.findAllByFarmIdAndFarmUserId) faria um Sequential Scan
 * completo da tabela, lendo todos os talhões para encontrar os de uma fazenda.
 * O índice abaixo resolve isso, reduzindo o custo de O(n) para O(log n).
 */
@Entity
@Table(schema = "field", name = "fields", indexes = {
        @Index(name = "idx_fields_farm_id_active", columnList = "farm_id, active")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: talhão sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_fields_created_by_client_request", columnNames = { "created_by", "client_request_id" })
})
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldJpaEntity implements ChangeTracked {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id", nullable = false)
    private FarmJpaEntity farm;

    /**
     * A chave do fazenda lida direto da coluna, sem junção. O Hibernate 7 não confia na chave estrangeira de um
     * alvo com @SQLRestriction: o caminho farm.id faz a junção, e o fazenda desativado some da consulta (e a
     * associação vira null ao carregar). As consultas de cascata usam esta coluna.
     */
    @Column(name = "farm_id", nullable = false, insertable = false, updatable = false)
    private Long farmId;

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

    // Ponto do talhão (WGS 84), opcional: ddl-auto=update cria 'double precision' nullable, sem reescrever a tabela.
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    // Colunas anuláveis: com ddl-auto=update entram sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "client_request_id")
    private UUID clientRequestId;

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

    /** A da associação quando ela existe (acabou de ser gravada ou foi carregada); a da coluna quando o fazenda está desativado. */
    public Long getFarmId() {
        return farm != null ? farm.getId() : farmId;
    }
}
