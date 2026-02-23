package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakConnectivityException extends KeycloakException {

    public KeycloakConnectivityException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE,
                (String) null);
    }

    public KeycloakConnectivityException(String message, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE,
                (String) null, cause);
    }
}
