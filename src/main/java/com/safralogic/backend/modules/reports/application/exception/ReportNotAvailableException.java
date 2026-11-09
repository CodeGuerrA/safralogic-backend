package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.shared.exception.BusinessException;

/**
 * 409 no download de um relatório que ainda não tem arquivo: REPORT_NOT_READY enquanto gera, REPORT_FAILED
 * quando a geração falhou. O código é estável para o app decidir sem ler texto: esperar ou pedir de novo.
 */
public class ReportNotAvailableException extends BusinessException {

    private final String publicCode;

    public ReportNotAvailableException(Long reportId, ReportStatus status) {
        this(reportId, status, status == ReportStatus.FAILED);
    }

    private ReportNotAvailableException(Long reportId, ReportStatus status, boolean failed) {
        super(failed ? "report.failed" : "report.not-ready", "Relatório " + reportId + " sem arquivo: " + status,
                HttpStatus.CONFLICT);
        this.publicCode = failed ? "REPORT_FAILED" : "REPORT_NOT_READY";
    }

    @Override
    public String getPublicCode() {
        return publicCode;
    }
}
