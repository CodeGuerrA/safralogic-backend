package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na atualização de usuário no Keycloak.
 */
public class KeycloakUpdateException extends BusinessException {

    public KeycloakUpdateException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_UPDATE_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public KeycloakUpdateException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_UPDATE_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakUpdateException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_UPDATE_FAILED.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
