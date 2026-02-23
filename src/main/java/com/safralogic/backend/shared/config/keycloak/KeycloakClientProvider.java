package com.safralogic.backend.shared.config.keycloak;

import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesAdmin;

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

    private final KeycloakPropertiesAdmin properties;
    private final Object lock = new Object();
    private volatile Keycloak client;

    public KeycloakClientProvider(KeycloakPropertiesAdmin properties) {
        this.properties = properties;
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
