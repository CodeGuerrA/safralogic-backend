package com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth;

import org.springframework.http.HttpEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.KeycloakRequestFactory;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakHttpExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakUrlProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Realiza o logout no Keycloak via endpoint /logout.
 *
 * Invalida o refresh token enviando client_id, client_secret e refresh_token
 * para o endpoint OpenID Connect de logout. O access token existente ainda será
 * válido até expirar (por isso o TTL do access token deve ser curto).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakLogout {

    private final KeycloakRequestFactory requestFactory;
    private final KeycloakUrlProvider urlProvider;
    private final KeycloakHttpExecutor httpExecutor;

    public void logout(String refreshToken) {
        HttpEntity<MultiValueMap<String, String>> request = requestFactory.createLogoutRequest(refreshToken);
        String logoutUrl = urlProvider.getLogoutUrl();

        httpExecutor.execute(logoutUrl, request, Void.class, "realizar logout");
        log.info("Logout realizado com sucesso");
    }
}
