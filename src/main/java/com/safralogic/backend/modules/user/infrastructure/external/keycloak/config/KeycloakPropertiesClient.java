package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * O cliente da aplicação no Keycloak. Serve às duas pontas: o login das pessoas (KeycloakHttpExecutor)
 * e a conta de serviço que o backend usa na API de administração (KeycloakConfig).
 */
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakPropertiesClient(
                String serverUrl,
                String realm,
                String clientId,
                String clientSecret) {
}
