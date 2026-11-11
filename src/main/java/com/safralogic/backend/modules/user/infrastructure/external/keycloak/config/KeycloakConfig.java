package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import java.util.concurrent.TimeUnit;

import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.ClientBuilderWrapper;
import org.keycloak.admin.client.JacksonProvider;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.ws.rs.client.Client;

/**
 * Cliente da API de administração do Keycloak (criar usuário, trocar senha, atribuir papel, encerrar
 * sessão).
 *
 * Entra com a conta de serviço do cliente da aplicação (client credentials), no realm da aplicação. O
 * papel manage-users do realm-management é o que essa conta precisa; ela não enxerga outro realm nem
 * muda a configuração deste. O token é pedido na primeira chamada e renovado pela própria biblioteca.
 */
@Configuration
public class KeycloakConfig {

    /** Mesma prioridade com que o cliente padrão da biblioteca registra o JacksonProvider. */
    private static final int JACKSON_PROVIDER_PRIORITY = 100;

    @Bean(destroyMethod = "close")
    public Keycloak keycloakAdminClient(KeycloakPropertiesClient properties, KeycloakHttpProperties httpProperties) {
        return KeycloakBuilder.builder()
                .serverUrl(properties.serverUrl())
                .realm(properties.realm())
                .clientId(properties.clientId())
                .clientSecret(properties.clientSecret())
                .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
                .resteasyClient(httpClientWithTimeouts(httpProperties))
                .build();
    }

    /**
     * O cliente que a biblioteca monta sozinha não tem prazo: um Keycloak travado prendia a chamada
     * (a revogação de sessões da limpeza remota, a troca de senha) para sempre. Este é o mesmo cliente
     * do ResteasyClientClassicProvider (ClientBuilderWrapper + JacksonProvider na prioridade 100),
     * só que com connect e read timeout.
     */
    private static Client httpClientWithTimeouts(KeycloakHttpProperties httpProperties) {
        return ClientBuilderWrapper.create(null, false)
                .connectTimeout(httpProperties.connectTimeout().toMillis(), TimeUnit.MILLISECONDS)
                .readTimeout(httpProperties.readTimeout().toMillis(), TimeUnit.MILLISECONDS)
                .register(JacksonProvider.class, JACKSON_PROVIDER_PRIORITY)
                .build();
    }
}
