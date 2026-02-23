package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha de autenticação no Keycloak
 * (credenciais inválidas, conta bloqueada, etc). HTTP 401.
 */
public class KeycloakAuthenticationException extends KeycloakException {

    public KeycloakAuthenticationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_AUTHENTICATION_FAILED.getErrorCode(), message,
                HttpStatus.UNAUTHORIZED, (String) null);
    }

    public KeycloakAuthenticationException(String message, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_AUTHENTICATION_FAILED.getErrorCode(), message,
                HttpStatus.UNAUTHORIZED, (String) null, cause);
    }
}
