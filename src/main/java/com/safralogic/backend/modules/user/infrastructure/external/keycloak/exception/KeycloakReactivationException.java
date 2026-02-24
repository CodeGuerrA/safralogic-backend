package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakReactivationException extends KeycloakException {

    public KeycloakReactivationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_REACTIVATION_FAILED.getErrorCode(), message,
                HttpStatus.INTERNAL_SERVER_ERROR,
                (String) null);
    }

    public KeycloakReactivationException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_REACTIVATION_FAILED.getErrorCode(), message,
                HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId);
    }

    public KeycloakReactivationException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_REACTIVATION_FAILED.getErrorCode(), message,
                HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId, cause);
    }
}
