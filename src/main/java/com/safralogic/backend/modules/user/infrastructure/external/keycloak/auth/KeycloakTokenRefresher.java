package com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth;

import org.keycloak.representations.AccessTokenResponse;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakIntegrationException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.KeycloakRequestFactory;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakErrorAnalyzer;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakHttpExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakResponseHandler;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakUrlProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;

/**
 * Renova o access token usando um refresh token no Keycloak via endpoint /token.
 *
 * Fluxo: valida o refresh token → monta a requisição com grant_type=refresh_token →
 * envia via KeycloakHttpExecutor com handler customizado para detectar "invalid_grant"
 * (refresh token expirado) → valida a resposta com KeycloakResponseHandler.
 *
 * O handler customizado (callback no httpExecutor.execute) permite lançar uma exceção
 * com mensagem específica quando o token está expirado, antes do tratamento genérico.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakTokenRefresher {

    private final KeycloakTokenValidator tokenValidator;
    private final KeycloakRequestFactory requestFactory;
    private final KeycloakUrlProvider urlProvider;
    private final KeycloakResponseHandler responseHandler;
    private final KeycloakErrorAnalyzer errorAnalyzer;
    private final KeycloakHttpExecutor httpExecutor;

    public AccessTokenResponse refreshAccessToken(String refreshToken) {
        tokenValidator.validate(refreshToken);

        HttpEntity<MultiValueMap<String, String>> request = requestFactory.createRefreshTokenRequest(refreshToken);
        String tokenUrl = urlProvider.getTokenUrl();

        ResponseEntity<AccessTokenResponse> response = httpExecutor.execute(
                tokenUrl, request, AccessTokenResponse.class, "renovar token",
                e -> {
                    if (errorAnalyzer.isInvalidGrant(e)) {
                        log.warn("Refresh token expirado ou já utilizado: {}", e.getResponseBodyAsString());
                        throw new KeycloakIntegrationException(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR, "Sessão expirada ou Token inválido. Por favor, faça login novamente.", null);
                    }
                });

        return responseHandler.handle(response);
    }
}
