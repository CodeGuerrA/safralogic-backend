package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando um usuário não é encontrado no Keycloak.
 */
public class KeycloakUserNotFoundException extends BusinessException {

    public KeycloakUserNotFoundException(String keycloakUserId) {
        super(KeycloakErrorCode.KEYCLOAK_USER_NOT_FOUND.getErrorCode(), "Usuario nao encontrado no Keycloak", HttpStatus.NOT_FOUND);
        addMetadata("keycloakUserId", keycloakUserId);
    }
}
