package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * 422: a mesma chave de idempotência chegou com outro assunto ou outra mensagem. Devolver o resultado antigo
 * diria "enviado" para um texto que nunca saiu (rascunho IETF "The Idempotency-Key HTTP Header Field", seção 2.7).
 */
public class ReportEmailKeyReusedException extends BusinessException {

    public ReportEmailKeyReusedException() {
        super("report.email.key-reused", "Idempotency-Key já usada com outro assunto ou mensagem",
                HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Override
    public String getPublicCode() {
        return "REPORT_EMAIL_KEY_REUSED";
    }
}
