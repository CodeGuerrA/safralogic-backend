package com.safralogic.backend.modules.producer.application.exception;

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
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public ProducerPersistenceException(ProducerErrorCode errorCode, String message, Long producerId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.producerErrorCode = errorCode;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public ProducerPersistenceException(String message, Long producerId, Throwable cause) {
        super(ProducerErrorCode.PRODUCER_UPDATE_FAILED.getMessageKey(), message, cause,
                HttpStatus.INTERNAL_SERVER_ERROR);
        this.producerErrorCode = ProducerErrorCode.PRODUCER_UPDATE_FAILED;
        this.producerId = producerId;
        addMetadata(METADATA_PRODUCER_ID, producerId);
    }
}
