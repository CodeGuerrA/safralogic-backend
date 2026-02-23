package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

public class KeycloakUserNotFoundException extends KeycloakException {

    public KeycloakUserNotFoundException(String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_NOT_FOUND.getErrorCode(), "Usuario nao encontrado no Keycloak",
                HttpStatus.NOT_FOUND, keycloakUserId);
    }
}
