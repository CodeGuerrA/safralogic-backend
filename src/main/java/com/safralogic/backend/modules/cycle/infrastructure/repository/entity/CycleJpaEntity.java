package com.safralogic.backend.modules.cycle.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

import lombok.*;

@Entity
// "Uma safra ativa por talhão" é o índice único parcial uk_cycles_one_active_per_field, criado por
// docs/sql/2026-11-cycle-one-active-per-field.sql: @Index não tem WHERE, então ele não aparece aqui.
@Table(schema = "cycle", name = "cycles", indexes = {
        @Index(name = "idx_cycles_field_id_status", columnList = "field_id, status")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: safra sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_cycles_created_by_client_request", columnNames = { "created_by", "client_request_id" })
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CycleJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    // Bloqueio otimista: lançar a colheita e concluir a safra ao mesmo tempo não pode sobrescrever um ao outro.
    // Tem de ser Long (não long): versão nula é entidade nova no merge, e com long o 0 também pareceria nova.
    // O DEFAULT 0 faz o ddl-auto=update acrescentar a coluna sem falhar nas safras que já existem
    // (docs/sql/2026-11-cycle-version.sql).
    @Version
    @Column(name = "version", nullable = false, columnDefinition = "bigint not null default 0")
    private Long version;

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

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "culture", nullable = false)
    private String culture;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CycleStatus status;

    // Colunas anuláveis: com ddl-auto=update entram sem reescrever a tabela.
    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "client_request_id")
    private UUID clientRequestId;

    // Colheita: anuláveis e sem DEFAULT, entram sem reescrever a tabela (docs/sql/2026-11-cycle-harvest.sql).
    @Column(name = "harvested_bags", precision = 12, scale = 2)
    private BigDecimal harvestedBags;

    @Column(name = "harvested_area_hectares", precision = 12, scale = 4)
    private BigDecimal harvestedAreaHectares;

    @Column(name = "sale_price_per_bag", precision = 10, scale = 2)
    private BigDecimal salePricePerBag;

    // Preço esperado: anulável e sem DEFAULT (docs/sql/2026-11-cycle-expected-price.sql).
    @Column(name = "expected_sale_price_per_bag", precision = 10, scale = 2)
    private BigDecimal expectedSalePricePerBag;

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
