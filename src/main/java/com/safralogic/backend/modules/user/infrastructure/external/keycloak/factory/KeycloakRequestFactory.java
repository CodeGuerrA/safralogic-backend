package com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory;

import org.keycloak.OAuth2Constants;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;

import lombok.RequiredArgsConstructor;

/**
 * Fábrica de requisições HTTP form-urlencoded para os endpoints do Keycloak.
 *
 * Cada método monta o body com os parâmetros específicos da operação (login, refresh, logout)
 * e adiciona automaticamente client_id e client_secret via createBaseFormData().
 * O buildRequest() encapsula a criação dos headers (Content-Type: application/x-www-form-urlencoded).
 */
@Component
@RequiredArgsConstructor
public class KeycloakRequestFactory {

    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public HttpEntity<MultiValueMap<String, String>> createLoginRequest(String username, String password, boolean offlineAccess) {
        MultiValueMap<String, String> formData = createBaseFormData();
        formData.add("grant_type", OAuth2Constants.PASSWORD);
        formData.add("username", username);
        formData.add("password", password);
        // offline_access gera refresh token offline, que sobrevive sem sinal por dias (app mobile)
        formData.add("scope", offlineAccess ? "email profile offline_access" : "email profile");

        return buildRequest(formData);
    }

    public HttpEntity<MultiValueMap<String, String>> createRefreshTokenRequest(String refreshToken) {
        MultiValueMap<String, String> formData = createBaseFormData();
        formData.add("grant_type", OAuth2Constants.REFRESH_TOKEN);
        formData.add("refresh_token", refreshToken);

        return buildRequest(formData);
    }

    public HttpEntity<MultiValueMap<String, String>> createLogoutRequest(String refreshToken) {
        MultiValueMap<String, String> formData = createBaseFormData();
        formData.add("refresh_token", refreshToken);

        return buildRequest(formData);
    }

    private MultiValueMap<String, String> createBaseFormData() {
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("client_id", keycloakPropertiesClient.clientId());
        formData.add("client_secret", keycloakPropertiesClient.clientSecret());
        return formData;
    }

    private HttpEntity<MultiValueMap<String, String>> buildRequest(MultiValueMap<String, String> formData) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        return new HttpEntity<>(formData, headers);
    }
}
