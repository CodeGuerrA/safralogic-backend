package com.safralogic.backend.modules.reports.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.reports.domain.enums.ReportType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Metadado de um relatório já gerado. O PDF em si vive no MinIO — aqui fica
 * apenas o objectKey que o localiza, mesmo padrão da análise de solo: laudo com
 * fotos embutidas passa de vários MB e não tem por que ocupar o banco.
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class Report {

    private Long id;
    private Long farmId;
    private Long fieldId;
    private Long cycleId;
    private ReportType type;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String observation;
    private boolean useAi;
    private String fileName;
    private String objectKey;

    /** Subject do JWT de quem gerou. É o dono: filtra a listagem e o download. */
    private String generatedBy;

    /**
     * Nome de exibição de quem gerou, capturado do token no momento da geração.
     * Fica separado do {@code generatedBy} de propósito: o id é identidade e não
     * muda; o nome é rótulo e pode mudar depois — o relatório registra quem era
     * na época, e a autorização nunca depende dele.
     */
    private String generatedByName;

    private LocalDateTime createdAt;

    /** Identificador de envio do app offline (idempotência, por usuário); nulo no web. */
    private UUID clientRequestId;

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }
}
