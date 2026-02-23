package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public abstract class KeycloakException extends BusinessException {

    private final String keycloakUserId;

    protected KeycloakException(String errorCode, String message, HttpStatus httpStatus,
            String keycloakUserId) {
        super(errorCode, message, httpStatus);
        this.keycloakUserId = keycloakUserId;
        if (keycloakUserId != null) {
            addMetadata("keycloakUserId", keycloakUserId);
        }
    }

    protected KeycloakException(String errorCode, String message, HttpStatus httpStatus,
            String keycloakUserId, Throwable cause) {
        super(errorCode, message, cause, httpStatus);
        this.keycloakUserId = keycloakUserId;
        if (keycloakUserId != null) {
            addMetadata("keycloakUserId", keycloakUserId);
        }
    }
}
