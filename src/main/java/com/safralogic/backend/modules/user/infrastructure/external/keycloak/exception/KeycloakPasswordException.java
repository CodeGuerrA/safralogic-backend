package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakPasswordException extends KeycloakException {

    public KeycloakPasswordException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED.getErrorCode(), message,
                HttpStatus.INTERNAL_SERVER_ERROR, (String) null);
    }

    public KeycloakPasswordException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED.getErrorCode(), message,
                HttpStatus.INTERNAL_SERVER_ERROR, keycloakUserId);
    }

    public KeycloakPasswordException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED.getErrorCode(), message,
                HttpStatus.INTERNAL_SERVER_ERROR, keycloakUserId, cause);
    }
}
