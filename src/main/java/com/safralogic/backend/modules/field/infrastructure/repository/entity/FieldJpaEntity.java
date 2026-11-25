package com.safralogic.backend.modules.field.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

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

    /**
     * Referência por id à fazenda (outro módulo): sem associação JPA e sem chave estrangeira. Quem grava
     * confere na aplicação que a fazenda existe e é do usuário (CreateFieldService); o dono do talhão é o da
     * fazenda, lido pela porta do módulo dela.
     */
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
}
