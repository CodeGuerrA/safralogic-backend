package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na atualização de senha no Keycloak.
 */
public class KeycloakPasswordException extends BusinessException {

    public KeycloakPasswordException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public KeycloakPasswordException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakPasswordException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
