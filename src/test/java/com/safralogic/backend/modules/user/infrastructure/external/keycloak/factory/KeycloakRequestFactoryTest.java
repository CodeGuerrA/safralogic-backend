package com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.util.MultiValueMap;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;

class KeycloakRequestFactoryTest {

    private final KeycloakRequestFactory factory = new KeycloakRequestFactory(
            new KeycloakPropertiesClient("http://kc", "realm", "client", "secret", "password"));

    @Test
    void should_RequestOfflineAccessScope_when_OfflineAccessIsTrue() {
        HttpEntity<MultiValueMap<String, String>> request = factory.createLoginRequest("user", "pass", true);

        assertThat(request.getBody().getFirst("scope")).isEqualTo("email profile offline_access");
    }

    @Test
    void should_KeepDefaultScope_when_OfflineAccessIsFalse() {
        HttpEntity<MultiValueMap<String, String>> request = factory.createLoginRequest("user", "pass", false);

        assertThat(request.getBody().getFirst("scope")).isEqualTo("email profile");
    }

    @Test
    void should_KeepPasswordGrantAndCredentials_when_OfflineAccessIsTrue() {
        MultiValueMap<String, String> body = factory.createLoginRequest("user", "pass", true).getBody();

        assertThat(body.getFirst("grant_type")).isEqualTo("password");
        assertThat(body.getFirst("username")).isEqualTo("user");
        assertThat(body.getFirst("client_id")).isEqualTo("client");
    }
}
