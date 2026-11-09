package com.safralogic.backend.shared.config.keycloak;

import org.keycloak.admin.client.Keycloak;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakHttpProperties;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesAdmin;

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
