package com.safralogic.backend.modules.user.infrastructure.external.keycloak.http;

import org.springframework.stereotype.Component;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import lombok.RequiredArgsConstructor;

/**
 * Monta as URLs dos endpoints OpenID Connect do Keycloak.
 *
 * Centraliza a construção das URLs para evitar duplicação de strings
 * como "/realms/{realm}/protocol/openid-connect/..." em cada classe.
 * Usa as propriedades configuradas em KeycloakPropertiesClient (serverUrl e realm).
 */
@Component
@RequiredArgsConstructor
public class KeycloakUrlProvider {

    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public String getTokenUrl() {
        return getBaseOpenIdConnectUrl() + "/token";
    }

    public String getLogoutUrl() {
        return getBaseOpenIdConnectUrl() + "/logout";
    }

    private String getBaseOpenIdConnectUrl() {
        return keycloakPropertiesClient.serverUrl() + "/realms/" +
                keycloakPropertiesClient.realm() + "/protocol/openid-connect";
    }
}
