package com.safralogic.backend.modules.producer.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.*;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.shared.sync.ChangeTracked;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'producers' no banco de dados.
 * Utilizada exclusivamente na camada de infraestrutura.
 *
 * SOFT DELETE:
 * O campo 'active' é o mecanismo de soft delete. Ao invés de executar um DELETE
 * SQL,
 * atualizamos active=false. O registro permanece no banco para fins de
 * integridade
 * referencial, mas fica invisível para o restante do sistema.
 *
 * @SQLRestriction("active = true") — adiciona automaticamente "AND active =
 * true"
 * em todas as queries geradas pelo JPA/Hibernate para esta entidade,
 * sem precisar filtrar manualmente em cada repositório ou serviço.
 */
@Entity
@Table(schema = "producer", name = "producers", indexes = {
        @Index(name = "idx_producers_user_id_active", columnList = "user_id, active")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: produtor sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_producers_user_client_request", columnNames = { "user_id", "client_request_id" }),
        // CPF/CNPJ e e-mail são únicos POR CONTA e só entre os ATIVOS (produtor excluído libera os dois): isso é
        // índice único parcial (WHERE active), que o @Index/@UniqueConstraint não sabem declarar. Eles são
        // uk_producers_user_document_active e uk_producers_user_email_active, criados por
        // docs/sql/2026-11-producer-unique-among-active.sql, que também apaga as constraints
        // uk_producers_user_document / uk_producers_user_email (valiam para as linhas excluídas também).
})
@SQLRestriction("active = true")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProducerJpaEntity implements ChangeTracked {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(nullable = false, name = "name")
    private String name;

    @Column(nullable = false, name = "email")
    private String email;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(nullable = false, name = "document")
    private String document;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, name = "document_type")
    private DocumentType documentType;

    @Column(nullable = false, name = "user_id")
    private String userId;

    // Coluna anulável: com ddl-auto=update entra sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "client_request_id")
    private UUID clientRequestId;

    @Builder.Default
    @OneToMany(mappedBy = "producer", fetch = FetchType.LAZY)
    private List<FarmJpaEntity> farms = new ArrayList<>();

    // Flag de soft delete. true=ativo, false=desativado (invisível nas queries).
    // @Builder.Default garante que novos registros já nasçam com active=true.
    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    // Quantidade de fazendas ativas do produtor, calculada pelo banco a cada leitura (não é coluna).
    @Formula("(SELECT COUNT(f.id) FROM farms f WHERE f.producer_id = id AND f.active = true)")
    private Integer farmCount;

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
}
