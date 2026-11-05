package com.safralogic.backend.modules.reports.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.reports.domain.enums.ReportType;

import jakarta.persistence.*;

import lombok.*;

@Entity
@Table(name = "reports", indexes = {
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

    /** Rótulo para exibição. A autorização usa generated_by, nunca este campo. */
    // Coluna anulável: com ddl-auto=update entra sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "client_request_id")
    private UUID clientRequestId;

    @Column(name = "generated_by_name")
    private String generatedByName;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
    }
}
