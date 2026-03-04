package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na exclusão de usuário no Keycloak.
 */
public class KeycloakDeletionException extends BusinessException {

    public KeycloakDeletionException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public KeycloakDeletionException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakDeletionException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
