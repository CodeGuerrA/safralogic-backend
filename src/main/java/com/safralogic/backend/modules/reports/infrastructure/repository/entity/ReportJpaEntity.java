package com.safralogic.backend.modules.reports.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.ColumnDefault;

import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.infrastructure.repository.converter.ReportFailureCodeConverter;
import com.safralogic.backend.modules.reports.infrastructure.repository.converter.ReportStatusConverter;

import jakarta.persistence.*;

import lombok.*;

@Entity
@Table(schema = "reports", name = "reports", indexes = {
        @Index(name = "idx_reports_generated_by", columnList = "generated_by"),
        @Index(name = "idx_reports_field_id", columnList = "field_id"),
        // Casa com o ORDER BY do histórico paginado (dono, mais recente primeiro, desempate por id).
        @Index(name = "idx_reports_generated_by_created_at", columnList = "generated_by, created_at, id")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: relatório sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_reports_generated_by_client_request", columnNames = { "generated_by", "client_request_id" })
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "field_id", nullable = false)
    private Long fieldId;

    /** Nulo quando o talhão ainda não tem safra cadastrada. */
    @Column(name = "cycle_id")
    private Long cycleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32)
    private ReportType type;

    @Column(name = "period_start")
    private LocalDate periodStart;

    @Column(name = "period_end")
    private LocalDate periodEnd;

    @Column(name = "observation", length = 2000)
    private String observation;

    @Column(name = "use_ai", nullable = false)
    private boolean useAi;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "object_key", nullable = false, unique = true)
    private String objectKey;

    @Column(name = "generated_by", nullable = false)
    private String generatedBy;

    // Chave de idempotência do pedido (reenvio do app). Coluna anulável: com ddl-auto=update entra sem
    // reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "client_request_id")
    private UUID clientRequestId;

    /** Rótulo para exibição. A autorização usa generated_by, nunca este campo. */
    @Column(name = "generated_by_name")
    private String generatedByName;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /*
     * Situação e motivo da falha pelo nome, com converter e não @Enumerated: com ddl-auto=update o Hibernate
     * gera CHECK (status IN (...)) e nunca a recria, e cada valor novo do enum quebraria o insert no banco
     * existente (memória hibernate-check-de-enum).
     *
     * O DEFAULT 'READY' faz as linhas de antes desta mudança (já arquivadas) entrarem prontas, sem
     * reescrever a tabela: ADD COLUMN com default constante é só metadado desde o PostgreSQL 11.
     */
    @Builder.Default
    @ColumnDefault("'READY'")
    @Convert(converter = ReportStatusConverter.class)
    @Column(name = "status", nullable = false, length = 16)
    private ReportStatus status = ReportStatus.READY;

    @Convert(converter = ReportFailureCodeConverter.class)
    @Column(name = "failure_code", length = 32)
    private ReportFailureCode failureCode;

    /** A troca de situação entra no feed de sincronização, que lê COALESCE(updated_at, created_at). */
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
}
