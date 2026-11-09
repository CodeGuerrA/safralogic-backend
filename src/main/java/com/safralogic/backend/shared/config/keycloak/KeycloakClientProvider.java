package com.safralogic.backend.shared.config.keycloak;

import java.util.concurrent.TimeUnit;

import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.ClientBuilderWrapper;
import org.keycloak.admin.client.JacksonProvider;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakHttpProperties;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesAdmin;

import jakarta.ws.rs.client.Client;

import lombok.extern.slf4j.Slf4j;

/**
 * Gerenciador de conexao com o Keycloak Admin API.
 *
 * Responsabilidades:
 * - Criar e manter uma conexao ativa com o Keycloak
 * - Reconectar automaticamente quando a conexao se torna invalida
 * - Gerenciar o ciclo de vida do cliente Keycloak
 *
 * Utiliza o padrao Double-Checked Locking para garantir thread-safety
 * na reconexao do cliente, evitando sincronizacao desnecessaria quando
 * o cliente esta valido.
 */
@Slf4j
public class KeycloakClientProvider {

    /** Mesma prioridade com que o cliente padrão da biblioteca registra o JacksonProvider. */
    private static final int JACKSON_PROVIDER_PRIORITY = 100;

    private final KeycloakPropertiesAdmin properties;
    private final KeycloakHttpProperties httpProperties;
    private final Object lock = new Object();
    private volatile Keycloak client;

    public KeycloakClientProvider(KeycloakPropertiesAdmin properties, KeycloakHttpProperties httpProperties) {
        this.properties = properties;
        this.httpProperties = httpProperties;
        this.client = createClient();
    }

    /**
     * Obtem o cliente Keycloak, reconectando automaticamente se necessario.
     * Utiliza Double-Checked Locking para thread-safety eficiente.
     */
    public Keycloak getClient() {
        if (!isClientValid()) {
            synchronized (lock) {
                if (!isClientValid()) {
                    reconnect();
                }
            }
        }
        return client;
    }

    /**
     * Forca a reconexao do cliente Keycloak.
     */
    public void refreshClient() {
        synchronized (lock) {
            log.info("Forcando refresh do cliente Keycloak");
            reconnect();
        }
    }

    private void reconnect() {
        log.info("Reconectando ao Keycloak");
        closeClientSafely();
        this.client = createClient();
        log.info("Reconexao ao Keycloak realizada com sucesso");
    }

    private Keycloak createClient() {
        return KeycloakBuilder.builder()
                .serverUrl(properties.serverUrl())
                .realm(properties.adminRealm())
                .username(properties.adminUsername())
                .password(properties.adminPassword())
                .clientId(properties.adminClientId())
                .grantType(OAuth2Constants.PASSWORD)
                .resteasyClient(newHttpClientWithTimeouts())
                .build();
    }

    /**
     * O cliente que a biblioteca monta sozinha não tem prazo: um Keycloak travado prendia a chamada
     * (a revogação de sessões da limpeza remota, a troca de senha) para sempre. Este é o mesmo cliente
     * do ResteasyClientClassicProvider (ClientBuilderWrapper + JacksonProvider na prioridade 100),
     * só que com connect e read timeout. Um cliente novo por conexão: o close() do Keycloak fecha o seu.
     */
    private Client newHttpClientWithTimeouts() {
        return ClientBuilderWrapper.create(null, false)
                .connectTimeout(httpProperties.connectTimeout().toMillis(), TimeUnit.MILLISECONDS)
                .readTimeout(httpProperties.readTimeout().toMillis(), TimeUnit.MILLISECONDS)
                .register(JacksonProvider.class, JACKSON_PROVIDER_PRIORITY)
                .build();
    }

    private boolean isClientValid() {
        if (client == null) {
            return false;
        }
        return validateConnection();
    }

    private boolean validateConnection() {
        try {
            client.tokenManager().getAccessToken();
            return true;
        } catch (Exception e) {
            log.warn("Cliente Keycloak invalido: {}", e.getMessage());
            return false;
        }
    }

    private void closeClientSafely() {
        if (client == null) {
            return;
        }
        try {
            client.close();
        } catch (Exception e) {
            log.warn("Erro ao fechar cliente Keycloak: {}", e.getMessage());
        }
    }
}
