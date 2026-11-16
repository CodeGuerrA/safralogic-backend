package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * 429 quando o usuário passou do limite de envios (por minuto ou por dia). O limite é por usuário, e não só
 * por IP: o IP roda antes do login e uma conta sozinha, trocando de IP, escaparia dele. O Retry-After diz
 * quantos segundos esperar.
 */
public class ReportEmailRateLimitException extends BusinessException {

    private final long retryAfterSeconds;

    public ReportEmailRateLimitException(long retryAfterSeconds) {
        super("report.email.rate-limit", "Limite de envios de e-mail por usuário atingido", HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    @Override
    public String getPublicCode() {
        return "REPORT_EMAIL_RATE_LIMIT";
    }

    @Override
    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
