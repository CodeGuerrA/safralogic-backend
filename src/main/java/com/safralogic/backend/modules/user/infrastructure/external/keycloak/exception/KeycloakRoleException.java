package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exception lançada quando ocorre erro ao gerenciar roles no Keycloak.
 */
public class KeycloakRoleException extends BusinessException {

    public KeycloakRoleException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public KeycloakRoleException(String message, String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }

    public KeycloakRoleException(String message, String keycloakUserId, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
