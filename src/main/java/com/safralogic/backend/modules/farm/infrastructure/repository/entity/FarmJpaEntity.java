package com.safralogic.backend.modules.farm.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.shared.sync.ChangeTracked;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'farms' no banco de dados.
 * Utilizada exclusivamente na camada de infraestrutura.
 *
 * SOFT DELETE:
 * O campo 'active' é o mecanismo de soft delete da fazenda.
 * @SQLRestriction("active = true") garante que apenas fazendas ativas sejam
 * retornadas automaticamente em todas as queries JPA.
 *
 * ÍNDICES:
 * O PostgreSQL NÃO cria índice automático em colunas de FK — apenas na PK
 * referenciada. Sem o índice em producer_id, qualquer busca de fazendas por
 * produtor (FarmRepository.findAllByProducerId) faria um Sequential Scan
 * completo da tabela, lendo todas as fazendas para encontrar as de um produtor.
 * O índice abaixo resolve isso, reduzindo o custo de O(n) para O(log n).
 */
@Entity
@Table(schema = "farm", name = "farms", indexes = {
        @Index(name = "idx_farms_producer_id_active", columnList = "producer_id, active")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: fazenda sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_farms_user_client_request", columnNames = { "user_id", "client_request_id" })
})
@SQLRestriction("active = true")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FarmJpaEntity implements ChangeTracked {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(nullable = false, name = "name")
    private String name;

    @Column(nullable = false, name = "city")
    private String city;

    @Column(nullable = false, length = 2, name = "state")
    private String state;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producer_id", nullable = false)
    private ProducerJpaEntity producer;

    /**
     * A chave do produtor lida direto da coluna, sem junção. O Hibernate 7 não confia na chave estrangeira de um
     * alvo com @SQLRestriction: o caminho producer.id faz a junção, e o produtor desativado some da consulta (e a
     * associação vira null ao carregar). As consultas de cascata usam esta coluna.
     */
    @Column(name = "producer_id", nullable = false, insertable = false, updatable = false)
    private Long producerId;

    @Column(nullable = false, name = "user_id")
    private String userId;

    // Coluna anulável: com ddl-auto=update entra sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "client_request_id")
    private UUID clientRequestId;

    @Formula("(SELECT COUNT(f.id) FROM fields f WHERE f.farm_id = id AND f.active = true)")
    private Integer fieldCount;


    // Coordenada geográfica (WGS 84), opcional. Com ddl-auto=update o Hibernate
    // cria estas colunas como 'double precision' nullable — sem table rewrite.
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Builder.Default
    @OneToMany(mappedBy = "farm", fetch = FetchType.LAZY)
    private List<FieldJpaEntity> fields = new ArrayList<>();

    // Flag de soft delete. true=ativa, false=desativada (invisível nas queries).
    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    // updatable=false: o createdAt é definido uma vez no @PrePersist e nunca mais
    // alterado.
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    // Preenchido automaticamente pelo JPA antes do primeiro INSERT.
    @PrePersist
    protected void onCreate() {
        createdAt = nowDateTime();
    }

    // Preenchido automaticamente pelo JPA antes de cada UPDATE.
    @PreUpdate
    protected void onUpdate() {
        updatedAt = nowDateTime();
    }

    /** A da associação quando ela existe (acabou de ser gravada ou foi carregada); a da coluna quando o produtor está desativado. */
    public Long getProducerId() {
        return producer != null ? producer.getId() : producerId;
    }
}
