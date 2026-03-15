package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando um produtor não é encontrado no sistema.
 * Segue o padrão de BusinessException para integração com o handler i18n e
 * mapeia para o status HTTP 404 Not Found.
 */
@Getter
public class ProducerNotFoundException extends BusinessException {

    private static final String METADATA_PRODUCER_ID = "identifier";
    private final ProducerErrorCode producerErrorCode;
    private final Long identifier;

    private static HttpStatus resolveStatus(ProducerErrorCode errorCode) {
        return switch (errorCode) {
            case PRODUCER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para recurso não encontrado com identificador.
     *
     * @param errorCode  Código de erro específico (geralmente PRODUCER_NOT_FOUND)
     * @param message    Mensagem de log interna
     * @param identifier Identificador do produtor não encontrado
     */
    public ProducerNotFoundException(ProducerErrorCode errorCode, String message, Long identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.producerErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null) {
            addMetadata(METADATA_PRODUCER_ID, identifier);
        }
    }

    /**
     * Construtor para recurso não encontrado com causa raiz.
     *
     * @param errorCode  Código de erro específico (geralmente PRODUCER_NOT_FOUND)
     * @param message    Mensagem de log interna
     * @param identifier Identificador do produtor não encontrado
     * @param cause      Causa original da exceção
     */
    public ProducerNotFoundException(ProducerErrorCode errorCode, String message, Long identifier, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.producerErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null) {
            addMetadata(METADATA_PRODUCER_ID, identifier);
        }
    }
}
