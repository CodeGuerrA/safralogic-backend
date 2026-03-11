package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio do módulo de Produtor.
 * Gerencia erros de validação (400), conflitos (409) e falhas técnicas (500).
 */
@Getter
public class ProducerBusinessException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final ProducerErrorCode producerErrorCode;
    private final String identifier;

    /**
     * Resolve o status HTTP com base no código de erro.
     */
    private static HttpStatus resolveStatus(ProducerErrorCode errorCode) {
        return switch (errorCode) {
            case EMAIL_ALREADY_EXISTS -> HttpStatus.CONFLICT;
            case EMAIL_UNCHANGED -> HttpStatus.BAD_REQUEST;
            case PRODUCER_CREATION_FAILED, PRODUCER_UPDATE_FAILED, PRODUCER_DELETION_FAILED -> 
                HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * Construtor para erros de negócio com identificador (ex: email, cpf).
     */
    public ProducerBusinessException(ProducerErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.producerErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }

    /**
     * Construtor para erros genéricos ou técnicos com causa raiz.
     */
    public ProducerBusinessException(ProducerErrorCode errorCode, String message, String identifier, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.producerErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }
}
