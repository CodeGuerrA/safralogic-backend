package com.safralogic.backend.modules.reports.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * Item do histórico "Relatórios Gerados".
 *
 * Devolve apenas IDs, sem resolver nomes de talhão e safra: a tela já os tem em
 * memória e resolve localmente (reports.js, renderReports). Fazer o join aqui
 * seria uma consulta por item — N+1 para exibir o que o cliente já sabe.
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
        LocalDateTime createdAt) {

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
                report.getCreatedAt());
    }
}
