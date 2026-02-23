package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "keycloak")
public record KeycloakPropertiesAdmin(
        String serverUrl,
        String adminRealm,
        String adminUsername,
        String adminPassword,
        String adminClientId
) {
}
