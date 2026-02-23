package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakCreationException extends KeycloakException {

    public KeycloakCreationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED.getErrorCode(), message, HttpStatus.BAD_REQUEST,
                (String) null);
    }

    public KeycloakCreationException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED.getErrorCode(), message, HttpStatus.BAD_REQUEST,
                keycloakUserId);
    }

    public KeycloakCreationException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED.getErrorCode(), message, HttpStatus.BAD_REQUEST,
                keycloakUserId, cause);
    }
}
