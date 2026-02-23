package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception lancada quando ocorre erro ao gerenciar roles no Keycloak.
 */
public class KeycloakRoleException extends KeycloakException {

    public KeycloakRoleException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                (String) null);
    }

    public KeycloakRoleException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId);
    }

    public KeycloakRoleException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                keycloakUserId, cause);
    }
}
