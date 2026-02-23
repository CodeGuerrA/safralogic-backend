package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando o Keycloak exige que o usuário troque a senha
 * temporária no primeiro acesso. HTTP 428 (Precondition Required).
 */
public class KeycloakPasswordChangeRequiredException extends KeycloakException {

    public KeycloakPasswordChangeRequiredException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_CHANGE_REQUIRED.getErrorCode(), message,
                HttpStatus.PRECONDITION_REQUIRED, (String) null);
    }
}
