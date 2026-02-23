package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakRollbackException extends KeycloakException {

    public KeycloakRollbackException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                (String) null);
    }

    public KeycloakRollbackException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId);
    }

    public KeycloakRollbackException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId, cause);
    }
}
