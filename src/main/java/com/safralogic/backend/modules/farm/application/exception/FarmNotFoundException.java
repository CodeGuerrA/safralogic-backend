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

    private static final String METADATA_FARM_ID = "identifier";
    private final FarmErrorCode farmErrorCode;
    private final Long identifier;

    private static HttpStatus resolveStatus(FarmErrorCode errorCode) {
        return switch (errorCode) {
            case FARM_NOT_FOUND -> HttpStatus.NOT_FOUND;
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
    public FarmNotFoundException(FarmErrorCode errorCode, String message, Long identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.farmErrorCode = errorCode;
        this.identifier = identifier;
        addMetadata(METADATA_FARM_ID, identifier);
    }
}
