package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro genérico de integração com o Keycloak.
 */
public class KeycloakIntegrationException extends BusinessException {

    public KeycloakIntegrationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR.getErrorCode(), message, HttpStatus.BAD_GATEWAY);
    }

    public KeycloakIntegrationException(String message, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR.getErrorCode(), message, cause, HttpStatus.BAD_GATEWAY);
    }
}
