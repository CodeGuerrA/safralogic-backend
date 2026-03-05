package com.safralogic.backend.modules.producer.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada para erros técnicos ou de persistência no módulo de Produtor.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class ProducerPersistenceException extends BusinessException {

    private static final String METADATA_PRODUCER_ID = "producerId";
    private final ProducerErrorCode producerErrorCode;
    private final Long producerId;

    /**
     * Construtor completo com código de erro, mensagem, ID do produtor e causa.
     */
    public ProducerPersistenceException(ProducerErrorCode errorCode, String message, Long producerId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.producerErrorCode = errorCode;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor com código padrão de erro de atualização, mensagem, ID do produtor
     * e causa.
     */
    public ProducerPersistenceException(String message, Long producerId, Throwable cause) {
        super(ProducerErrorCode.PRODUCER_UPDATE_FAILED.getMessageKey(), message, cause,
                HttpStatus.INTERNAL_SERVER_ERROR);
        this.producerErrorCode = ProducerErrorCode.PRODUCER_UPDATE_FAILED;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor com código de erro, mensagem e ID do produtor.
     */
    public ProducerPersistenceException(ProducerErrorCode errorCode, String message, Long producerId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.producerErrorCode = errorCode;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor com código padrão de erro de atualização, mensagem e ID do
     * produtor.
     */
    public ProducerPersistenceException(String message, Long producerId) {
        super(ProducerErrorCode.PRODUCER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.producerErrorCode = ProducerErrorCode.PRODUCER_UPDATE_FAILED;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }
}
