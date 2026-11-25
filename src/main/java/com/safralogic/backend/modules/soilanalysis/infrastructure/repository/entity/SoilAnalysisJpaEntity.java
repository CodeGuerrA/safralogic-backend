package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

import jakarta.persistence.*;

import lombok.*;

@Entity
@Table(schema = "soilanalysis", name = "soil_analyses", indexes = {
        @Index(name = "idx_soil_analyses_field_id", columnList = "field_id"),
        @Index(name = "idx_soil_analyses_cycle_id", columnList = "cycle_id")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: laudo sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_soil_analyses_created_by_client_request", columnNames = { "created_by", "client_request_id" })
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SoilAnalysisJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "field_id", nullable = false)
    private Long fieldId;

    @Column(name = "cycle_id")
    private Long cycleId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "object_key", nullable = false, unique = true)
    private String objectKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "extraction_status", length = 20)
    private ExtractionStatus extractionStatus;

    @Column(name = "extracted_at")
    private LocalDateTime extractedAt;

    /** Qual modelo leu o laudo: a leitura muda quando o modelo muda. */
    @Column(name = "extraction_model", length = 60)
    private String extractionModel;

    @Column(name = "prompt_version", length = 20)
    private String promptVersion;

    @Column(name = "lab_name", length = 120)
    private String labName;

    /** Tudo que o laudo trouxe, como veio — inclusive o que ainda não modelamos. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_extraction", columnDefinition = "jsonb")
    private String rawExtraction;

    /** Quem revisou os valores lidos (sub do token do Keycloak) e quando. */
    @Column(name = "reviewed_by", length = 64)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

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

    // Colunas anuláveis: com ddl-auto=update entram sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "client_request_id")
    private UUID clientRequestId;
}
