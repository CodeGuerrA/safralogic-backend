package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando o Keycloak exige que o usuário troque a senha temporária no primeiro acesso.
 */
public class KeycloakPasswordChangeRequiredException extends BusinessException {

    public KeycloakPasswordChangeRequiredException(String message) {
        super(KeycloakErrorCode.KEYCLOAK_PASSWORD_CHANGE_REQUIRED.getErrorCode(), message, HttpStatus.PRECONDITION_REQUIRED);
    }
}
