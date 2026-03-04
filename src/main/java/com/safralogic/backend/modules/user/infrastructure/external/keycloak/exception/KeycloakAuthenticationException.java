package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha de autenticação no Keycloak.
 */
public class KeycloakAuthenticationException extends BusinessException {

    public KeycloakAuthenticationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_AUTHENTICATION_FAILED.getErrorCode(), message, HttpStatus.UNAUTHORIZED);
    }

    public KeycloakAuthenticationException(String message, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_AUTHENTICATION_FAILED.getErrorCode(), message, cause, HttpStatus.UNAUTHORIZED);
    }
}
