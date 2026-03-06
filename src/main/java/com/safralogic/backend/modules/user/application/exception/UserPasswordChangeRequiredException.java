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
public class UserPasswordChangeRequiredException extends BusinessException {

    private static final String METADATA_USERNAME = "username";
    private final UserErrorCode userErrorCode;
    private final String username;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode  Código de erro específico do domínio
     * @param message    Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public UserPasswordChangeRequiredException(UserErrorCode errorCode, String message, String username) {
        super(errorCode.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = errorCode;
        this.username = username;
        if (username != null)
            addMetadata(METADATA_USERNAME, username);
    }
}
