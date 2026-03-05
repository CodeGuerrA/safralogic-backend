package com.safralogic.backend.modules.farm.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando uma fazenda não é encontrada no sistema.
 */
@Getter
public class FarmNotFoundException extends BusinessException {

    private static final String METADATA_FARM_ID = "farmId";
    private final FarmErrorCode farmErrorCode;
    private final Long farmId;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public FarmNotFoundException(FarmErrorCode errorCode, String message, Long farmId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public FarmNotFoundException(String message, Long farmId, Throwable cause) {
        super(FarmErrorCode.FARM_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.farmErrorCode = FarmErrorCode.FARM_NOT_FOUND;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }
}
