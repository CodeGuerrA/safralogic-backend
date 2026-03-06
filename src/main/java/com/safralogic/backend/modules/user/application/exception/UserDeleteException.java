package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
/**
 * Exceção padronizada para o módulo.
 * Implementa a regra de 2 construtores para separação de responsabilidades
 * entre camadas.
 */
public class UserDeleteException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final UserErrorCode userErrorCode;
    private final String identifier;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return errorCode == UserErrorCode.USER_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode  Código de erro específico do domínio
     * @param message    Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public UserDeleteException(UserErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }
}
