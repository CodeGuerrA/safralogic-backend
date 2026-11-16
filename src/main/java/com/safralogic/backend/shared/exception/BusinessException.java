package com.safralogic.backend.shared.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Exceção base abstrata para todas as exceções de negócio da aplicação.
 * Imutável por design - subclasses definem seus próprios campos finais se
 * necessário.
 */
@Getter
public abstract class BusinessException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;

    protected BusinessException(String errorCode, String message, HttpStatus httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    protected BusinessException(String errorCode, String message, Throwable cause, HttpStatus httpStatus) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    /** Código estável para o app decidir sem ler texto; nulo na maioria das exceções (e então fora do corpo). */
    public String getPublicCode() {
        return null;
    }

    /** Segundos até a pessoa poder tentar de novo (cabeçalho Retry-After do 429); nulo nas demais exceções. */
    public Long getRetryAfterSeconds() {
        return null;
    }
}
