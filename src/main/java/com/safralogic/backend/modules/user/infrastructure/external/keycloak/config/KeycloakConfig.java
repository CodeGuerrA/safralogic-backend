package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import org.keycloak.admin.client.Keycloak;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class KeycloakConfig {

    private final KeycloakPropertiesAdmin keycloakPropertiesAdmin;
    private final KeycloakHttpProperties keycloakHttpProperties;

    @Bean
    public KeycloakClientProvider keycloakClientProvider() {
        return new KeycloakClientProvider(keycloakPropertiesAdmin, keycloakHttpProperties);
    }

    @Bean
    public Keycloak keycloakAdminClient(KeycloakClientProvider provider) {
        return provider.getClient();
    }
}
