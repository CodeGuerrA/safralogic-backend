package com.safralogic.backend.modules.farm.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio e falhas técnicas do módulo de
 * Fazenda.
 * Segue o padrão estabelecido no módulo de Produtor.
 */
@Getter
public class FarmBusinessException extends BusinessException {

    private static final String METADATA_FARM_ID = "farmId";
    private final FarmErrorCode farmErrorCode;
    private final Long farmId;

    private static HttpStatus resolveStatus(FarmErrorCode errorCode) {
        return switch (errorCode) {
            case FARM_UPDATE_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            case FARM_CREATION_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            case FARM_DEACTIVATION_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            case FARM_READ_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode  Código de erro específico do domínio
     * @param message    Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public FarmBusinessException(FarmErrorCode errorCode, String message, Long farmId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.)
     * mantendo o contexto.
     *
     * @param message    Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause      A causa raiz da exceção
     */
    public FarmBusinessException(FarmErrorCode errorCode, String message, Long farmId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }
}
