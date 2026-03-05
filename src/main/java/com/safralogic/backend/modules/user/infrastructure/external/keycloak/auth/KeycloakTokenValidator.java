package com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakIntegrationException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;

/**
 * Valida se o refresh token não é nulo nem vazio antes de enviar ao Keycloak.
 *
 * Evita fazer uma chamada HTTP desnecessária quando o token é claramente inválido.
 * Usado pelo KeycloakTokenRefresher antes de tentar renovar o token.
 */
@Component
public class KeycloakTokenValidator {

    public void validate(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new KeycloakIntegrationException(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR, "Refresh token inválido. Faça login novamente.", null);
        }
    }
}
