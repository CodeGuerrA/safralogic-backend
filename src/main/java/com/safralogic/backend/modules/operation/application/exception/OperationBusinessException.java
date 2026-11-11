package com.safralogic.backend.modules.operation.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio e falhas técnicas do módulo de
 * Operação Agrícola.
 * Segue o padrão estabelecido nos módulos de Produtor, Fazenda e Talhão.
 */
@Getter
public class OperationBusinessException extends BusinessException {

    private final OperationErrorCode operationErrorCode;
    private final Long operationId;

    private static HttpStatus resolveStatus(OperationErrorCode errorCode) {
        return switch (errorCode) {
            case OPERATION_CREATION_FAILED, OPERATION_UPDATE_FAILED, OPERATION_DEACTIVATION_FAILED,
                    OPERATION_READ_FAILED ->
                HttpStatus.INTERNAL_SERVER_ERROR;
            case OPERATION_NO_ACTIVE_CYCLE, OPERATION_CYCLE_COMPLETED -> HttpStatus.UNPROCESSABLE_ENTITY;
            case OPERATION_CLIENT_REQUEST_ID_CONFLICT -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     *
     * @param errorCode   Código de erro específico do domínio
     * @param message     Mensagem detalhada para log e depuração
     * @param operationId Identificador do recurso relacionado
     */
    public OperationBusinessException(OperationErrorCode errorCode, String message, Long operationId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     *
     * @param errorCode   Código de erro específico do domínio
     * @param message     Mensagem descrevendo a falha técnica
     * @param operationId Identificador do recurso relacionado
     * @param cause       A causa raiz da exceção
     */
    public OperationBusinessException(OperationErrorCode errorCode, String message, Long operationId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
    }

    /**
     * A recusa da entidade, que não conhece HTTP, vira a exceção que a API e o chat sabem responder, com o
     * mesmo código e a mesma mensagem.
     */
    public OperationBusinessException(OperationStateException refusal) {
        this(refusal.getErrorCode(), refusal.getMessage(), refusal.getOperationId(), refusal);
    }
}
