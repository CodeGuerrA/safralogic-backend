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

    private static final String METADATA_PRODUCER_ID = "producerId";
    private final ProducerErrorCode producerErrorCode;
    private final Long producerId;

    /**
     * Construtor para recurso não encontrado com identificador.
     * 
     * @param errorCode Código de erro específico (geralmente PRODUCER_NOT_FOUND)
     * @param message Mensagem de log interna
     * @param producerId ID do produtor não encontrado
     */
    public ProducerNotFoundException(ProducerErrorCode errorCode, String message, Long producerId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.producerErrorCode = errorCode;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor para recurso não encontrado com causa raiz.
     * 
     * @param message Mensagem de log interna
     * @param producerId ID do produtor não encontrado
     * @param cause Causa original da exceção
     */
    public ProducerNotFoundException(String message, Long producerId, Throwable cause) {
        super(ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.producerErrorCode = ProducerErrorCode.PRODUCER_NOT_FOUND;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }
}
