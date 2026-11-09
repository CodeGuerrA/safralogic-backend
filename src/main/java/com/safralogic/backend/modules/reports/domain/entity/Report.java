package com.safralogic.backend.modules.reports.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Metadado de um relatório pedido. O PDF em si vive no storage — aqui fica
 * apenas o objectKey que o localiza, mesmo padrão da análise de solo: laudo com
 * fotos embutidas passa de vários MB e não tem por que ocupar o banco.
 *
 * <p>O objectKey nasce com o pedido, antes do PDF existir: o arquivamento só
 * grava nele, e o retry regrava a mesma chave sem deixar arquivo órfão.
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

    private ReportStatus status;

    /** Preenchido só em FAILED. */
    private ReportFailureCode failureCode;

    public boolean isReady() {
        return status == ReportStatus.READY;
    }

    public Report markReady() {
        return moveTo(ReportStatus.READY, null);
    }

    public Report markFailed(ReportFailureCode reason) {
        return moveTo(ReportStatus.FAILED, reason);
    }

    private Report moveTo(ReportStatus next, ReportFailureCode reason) {
        if (status == null || !status.canTransitionTo(next)) {
            throw new IllegalStateException("Relatório " + id + " não passa de " + status + " para " + next);
        }
        return toBuilder().status(next).failureCode(reason).build();
    }

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }
}
