package com.safralogic.backend.modules.operation.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.shared.sync.ChangeTracked;

import lombok.*;

/**
 * Entidade JPA de Operação.
 *
 * ÍNDICES:
 * O PostgreSQL NÃO cria índice automático em colunas de FK — apenas na PK
 * referenciada. Sem o índice em field_id, qualquer busca de operações por
 * talhão
 * (OperationRepository.findByFieldId) faria um Sequential Scan completo da
 * tabela, lendo todas as operações para encontrar as de um talhão.
 * O índice abaixo resolve isso, reduzindo o custo de O(n) para O(log n).
 */
@Entity
@Table(schema = "operation", name = "operations", indexes = {
        @Index(name = "idx_operations_field_id_active", columnList = "field_id, active")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: operação sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_operations_created_by_client_request", columnNames = { "created_by", "client_request_id" })
})
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationJpaEntity implements ChangeTracked {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "field_id", nullable = false)
    private FieldJpaEntity field;

    /**
     * A chave do talhão lida direto da coluna, sem junção. O Hibernate 7 não confia na chave estrangeira de um
     * alvo com @SQLRestriction: o caminho field.id faz a junção, e o talhão desativado some da consulta (e a
     * associação vira null ao carregar). As consultas de cascata usam esta coluna.
     */
    @Column(name = "field_id", nullable = false, insertable = false, updatable = false)
    private Long fieldId;
    
    @Column(name = "cycle_id")
    private Long cycleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OperationType type;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private OperationStatus status = OperationStatus.PENDING;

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

    // Anulável e sem DEFAULT: com ddl-auto=update a coluna entra sem reescrever a tabela (docs/sql).
    @Column(name = "cost", precision = 12, scale = 2)
    private BigDecimal cost;

    @Column(name = "completion_notes", columnDefinition = "TEXT")
    private String completionNotes;

    @Column(name = "visita_vinculada")
    private Long linkedVisitId;

    // Colunas anuláveis: com ddl-auto=update entram sem reescrever a tabela e as linhas antigas ficam nulas.
    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "client_request_id")
    private UUID clientRequestId;

    // Colunas anuláveis e sem DEFAULT (retrato do ZARC no plantio): com ddl-auto=update entram sem reescrever a tabela.
    @Embedded
    private OperationZarcProofEmbeddable zarcProof;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    // Anuláveis: com ddl-auto=update a coluna entra sem reescrever a tabela. O feed de sincronização
    // lê COALESCE(updated_at, created_at), então linha antiga sem data usa o preenchimento em SQL (docs/sql).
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

    /** A da associação quando ela existe (acabou de ser gravada ou foi carregada); a da coluna quando o talhão está desativado. */
    public Long getFieldId() {
        return field != null ? field.getId() : fieldId;
    }
}
