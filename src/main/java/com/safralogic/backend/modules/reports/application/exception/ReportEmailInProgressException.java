package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 409: o mesmo envio (mesma chave de idempotência) ainda está em andamento; esperar a confirmação. */
public class ReportEmailInProgressException extends BusinessException {

    public ReportEmailInProgressException() {
        super("report.email.in-progress", "Envio com a mesma chave ainda em andamento", HttpStatus.CONFLICT);
    }

    @Override
    public String getPublicCode() {
        return "REPORT_EMAIL_IN_PROGRESS";
    }
}
