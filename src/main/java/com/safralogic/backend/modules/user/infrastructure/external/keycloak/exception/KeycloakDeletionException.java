package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakDeletionException extends KeycloakException {

    public KeycloakDeletionException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                (String) null);
    }

    public KeycloakDeletionException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId);
    }

    public KeycloakDeletionException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId, cause);
    }
}
