package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro de conectividade com o Keycloak.
 */
public class KeycloakConnectivityException extends BusinessException {

    public KeycloakConnectivityException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE);
    }

    public KeycloakConnectivityException(String message, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR.getErrorCode(), message, cause, HttpStatus.SERVICE_UNAVAILABLE);
    }
}
