package com.safralogic.backend.modules.operation.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
/**
 * Exceção padronizada para o módulo.
 * Implementa a regra de 2 construtores para separação de responsabilidades entre camadas.
 */
public class OperationPersistenceException extends BusinessException {

    private static final String METADATA_OPERATION_ID = "operationId";
    private final OperationErrorCode operationErrorCode;
    private final Long operationId;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public OperationPersistenceException(OperationErrorCode errorCode, String message, Long operationId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public OperationPersistenceException(String message, Long operationId, Throwable cause) {
        super(OperationErrorCode.OPERATION_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.operationErrorCode = OperationErrorCode.OPERATION_UPDATE_FAILED;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }
}
