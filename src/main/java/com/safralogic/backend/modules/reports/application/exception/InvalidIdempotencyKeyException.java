package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 400: o cabeçalho Idempotency-Key não tem o formato aceito. */
public class InvalidIdempotencyKeyException extends BusinessException {

    public InvalidIdempotencyKeyException() {
        super("report.email.invalid-idempotency-key", "Idempotency-Key fora do formato", HttpStatus.BAD_REQUEST);
    }

    @Override
    public String getPublicCode() {
        return "INVALID_IDEMPOTENCY_KEY";
    }
}
