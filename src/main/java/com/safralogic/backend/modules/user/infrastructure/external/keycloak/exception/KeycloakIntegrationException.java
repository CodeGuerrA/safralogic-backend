package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakIntegrationException extends KeycloakException {

    public KeycloakIntegrationException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR.getErrorCode(), message, HttpStatus.BAD_GATEWAY,
                (String) null);
    }

    public KeycloakIntegrationException(String message, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR.getErrorCode(), message, HttpStatus.BAD_GATEWAY,
                (String) null, cause);
    }
}
