package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando um usuário não é encontrado no sistema.
 * Segue o padrão de BusinessException com resolveStatus para consistência.
 */
@Getter
public class UserNotFoundException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final UserErrorCode userErrorCode;
    private final String identifier;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return switch (errorCode) {
            case USER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     *
     * @param errorCode  Código de erro específico do domínio
     * @param message    Mensagem detalhada para log e depuração
     * @param identifier Identificador do usuário (ID, Email, etc.)
     */
    public UserNotFoundException(UserErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null) {
            addMetadata(METADATA_IDENTIFIER, identifier);
        }
    }
}
