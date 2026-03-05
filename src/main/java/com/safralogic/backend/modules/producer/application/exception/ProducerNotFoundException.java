package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando um produtor não é encontrado no sistema.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class ProducerNotFoundException extends BusinessException {

    private static final String METADATA_PRODUCER_ID = "producerId";
    private final ProducerErrorCode producerErrorCode;
    private final Long producerId;

    /**
     * Construtor completo com código de erro, mensagem, ID do produtor e causa.
     */
    public ProducerNotFoundException(ProducerErrorCode errorCode, String message, Long producerId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.producerErrorCode = errorCode;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor com mensagem padrão de produtor não encontrado, ID do produtor e
     * causa.
     */
    public ProducerNotFoundException(String message, Long producerId, Throwable cause) {
        super(ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.producerErrorCode = ProducerErrorCode.PRODUCER_NOT_FOUND;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor com código de erro, mensagem e ID do produtor.
     */
    public ProducerNotFoundException(ProducerErrorCode errorCode, String message, Long producerId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.producerErrorCode = errorCode;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor com mensagem padrão de produtor não encontrado e ID do produtor.
     */
    public ProducerNotFoundException(String message, Long producerId) {
        super(ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.producerErrorCode = ProducerErrorCode.PRODUCER_NOT_FOUND;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor simplificado que recebe apenas o ID do produtor.
     * Útil para chamadas breves em serviços de busca.
     */
    public ProducerNotFoundException(Long producerId) {
        this("Produtor nao encontrado", producerId);
    }
}
