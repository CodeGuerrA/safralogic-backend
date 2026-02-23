package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "keycloak")
public record KeycloakPropertiesClient(
                String serverUrl,
                String realm,
                String clientId,
                String clientSecret,
                String grantType) {
}
