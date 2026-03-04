package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na reativação de usuário no Keycloak.
 */
public class KeycloakReactivationException extends BusinessException {

    public KeycloakReactivationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_USER_REACTIVATION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public KeycloakReactivationException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_REACTIVATION_FAILED.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakReactivationException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_USER_REACTIVATION_FAILED.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
