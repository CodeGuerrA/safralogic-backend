package com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth;

import org.keycloak.representations.AccessTokenResponse;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.KeycloakRequestFactory;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakHttpExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakResponseHandler;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakUrlProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Realiza a autenticação de usuário no Keycloak via endpoint /token.
 *
 * Monta a requisição com grant_type=password usando KeycloakRequestFactory,
 * envia via KeycloakHttpExecutor e valida a resposta com KeycloakResponseHandler.
 * Retorna o AccessTokenResponse cru do Keycloak — a conversão para AuthTokenResult
 * é feita pelo KeycloakAuthAdapter.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakAuthenticator {

    private final KeycloakUrlProvider urlProvider;
    private final KeycloakRequestFactory requestFactory;
    private final KeycloakResponseHandler responseHandler;
    private final KeycloakHttpExecutor httpExecutor;

    public AccessTokenResponse authenticate(String username, String password, boolean offlineAccess) {
        log.debug("Iniciando autenticação");

        HttpEntity<MultiValueMap<String, String>> request = requestFactory.createLoginRequest(username, password, offlineAccess);
        String tokenUrl = urlProvider.getTokenUrl();

        ResponseEntity<AccessTokenResponse> response = httpExecutor.execute(
                tokenUrl, request, AccessTokenResponse.class, "autenticar");

        return responseHandler.handle(response);
    }
}
