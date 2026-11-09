package com.safralogic.backend.modules.reports.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * Item do histórico "Relatórios Gerados".
 *
 * Devolve apenas IDs, sem resolver nomes de talhão e safra: a tela já os tem em
 * memória e resolve localmente (reports.js, renderReports). Fazer o join aqui
 * seria uma consulta por item — N+1 para exibir o que o cliente já sabe.
 *
 * {@code status} diz se o PDF já pode ser aberto (READY), ainda está em geração
 * (GENERATING) ou falhou (FAILED, com {@code failureCode}); o JSON omite o
 * failureCode nulo (default-property-inclusion=non_null).
 */
public record ReportResponseDTO(
        Long id,
        Long farmId,
        Long fieldId,
        Long cycleId,
        ReportType type,
        LocalDate periodStart,
        LocalDate periodEnd,
        String observation,
        boolean useAi,
        String fileName,
        String generatedBy,
        String generatedByName,
        LocalDateTime createdAt,
        ReportStatus status,
        ReportFailureCode failureCode) {

    public static ReportResponseDTO from(Report report) {
        return new ReportResponseDTO(
                report.getId(),
                report.getFarmId(),
                report.getFieldId(),
                report.getCycleId(),
                report.getType(),
                report.getPeriodStart(),
                report.getPeriodEnd(),
                report.getObservation(),
                report.isUseAi(),
                report.getFileName(),
                report.getGeneratedBy(),
                report.getGeneratedByName(),
                report.getCreatedAt(),
                report.getStatus(),
                report.getFailureCode());
    }
}
