package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha no rollback de operações no Keycloak.
 */
public class KeycloakRollbackException extends BusinessException {

    public KeycloakRollbackException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public KeycloakRollbackException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakRollbackException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
