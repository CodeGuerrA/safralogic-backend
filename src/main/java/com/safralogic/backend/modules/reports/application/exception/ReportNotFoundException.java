package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 404: relatório inexistente ou de outro usuário, sem distinguir (não vira oráculo de enumeração). */
public class ReportNotFoundException extends BusinessException {

    public ReportNotFoundException(Long reportId) {
        super("report.not-found", "Relatório " + reportId + " não encontrado", HttpStatus.NOT_FOUND);
    }
}
