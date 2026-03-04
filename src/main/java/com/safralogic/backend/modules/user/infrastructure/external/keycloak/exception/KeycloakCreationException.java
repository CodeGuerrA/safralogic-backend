package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na criação de usuário no Keycloak.
 */
public class KeycloakCreationException extends BusinessException {

    public KeycloakCreationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED.getErrorCode(), message, HttpStatus.BAD_REQUEST);
    }

    public KeycloakCreationException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED.getErrorCode(), message, HttpStatus.BAD_REQUEST);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakCreationException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED.getErrorCode(), message, cause, HttpStatus.BAD_REQUEST);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
