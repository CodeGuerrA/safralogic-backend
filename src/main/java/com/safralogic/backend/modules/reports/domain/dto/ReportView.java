package com.safralogic.backend.modules.reports.domain.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * Modelo de leitura que a facade entrega à borda HTTP: o que a tela mostra do relatório, sem a chave do
 * arquivo no storage nem o identificador de envio. A borda mapeia daqui e não conhece a entidade do domínio.
 */
public record ReportView(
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

    public static ReportView from(Report report) {
        return new ReportView(report.getId(), report.getFarmId(), report.getFieldId(), report.getCycleId(),
                report.getType(), report.getPeriodStart(), report.getPeriodEnd(), report.getObservation(),
                report.isUseAi(), report.getFileName(), report.getGeneratedBy(), report.getGeneratedByName(),
                report.getCreatedAt(), report.getStatus(), report.getFailureCode());
    }
}
