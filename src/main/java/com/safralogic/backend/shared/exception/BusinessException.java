package com.safralogic.backend.shared.exception;

import java.util.HashMap;
import java.util.Map;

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
    private final Map<String, Object> metadata = new HashMap<>();

    /** Código estável para o app decidir sem ler texto; nulo na maioria das exceções (e então fora do corpo). */
    private String publicCode;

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

    protected void setPublicCode(String publicCode) {
        this.publicCode = publicCode;
    }

    public void addMetadata(String key, Object value) {
        if (value != null) {
            metadata.put(key, value);
        }
    }
}
