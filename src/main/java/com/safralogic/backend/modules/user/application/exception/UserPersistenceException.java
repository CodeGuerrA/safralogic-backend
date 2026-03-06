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
public class UserPersistenceException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.)
     * mantendo o contexto.
     *
     * @param message    Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause      A causa raiz da exceção
     */
    public UserPersistenceException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
