package com.safralogic.backend.shared.config.keycloak;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakHttpProperties;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesAdmin;
import com.sun.net.httpserver.HttpServer;

/**
 * Cliente da API de administração do Keycloak (revogar sessões, trocar senha, criar usuário). A
 * biblioteca montava um cliente sem prazo; o provedor agora monta o mesmo cliente, com prazo.
 */
class KeycloakClientProviderTimeoutTest {

    private static final KeycloakHttpProperties SHORT = new KeycloakHttpProperties(Duration.ofSeconds(1),
            Duration.ofMillis(300));

    private static KeycloakPropertiesAdmin adminAt(int port) {
        return new KeycloakPropertiesAdmin("http://127.0.0.1:" + port, "master", "admin", "senha-de-teste",
                "admin-cli");
    }

    @Test
    void adminClient_keycloakThatNeverAnswers_givesUpAtTheReadTimeout() throws Exception {
        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - servidor mudo em localhost só para medir o timeout; nenhum dado trafega
        try (ServerSocket silentKeycloak = new ServerSocket(0)) {
            KeycloakClientProvider provider = new KeycloakClientProvider(adminAt(silentKeycloak.getLocalPort()), SHORT);

            assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertThatThrownBy(
                    () -> provider.getClient().tokenManager().getAccessToken())
                    .hasRootCauseInstanceOf(SocketTimeoutException.class));
        }
    }

    @Test
    void adminClient_withTheTimeouts_stillReadsTheKeycloakJson() throws Exception {
        // Trocar o cliente da biblioteca não pode perder o leitor de JSON (JacksonProvider).
        HttpServer keycloak = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        keycloak.createContext("/realms/master/protocol/openid-connect/token", exchange -> {
            byte[] body = "{\"access_token\":\"token-de-teste\",\"expires_in\":60,\"token_type\":\"Bearer\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            } catch (IOException ignored) {
                // o cliente fechou antes; o teste falha pelo assert, não aqui
            }
        });
        keycloak.start();
        try {
            KeycloakClientProvider provider = new KeycloakClientProvider(adminAt(keycloak.getAddress().getPort()), SHORT);

            assertThat(provider.getClient().tokenManager().getAccessTokenString()).isEqualTo("token-de-teste");
        } finally {
            keycloak.stop(0);
        }
    }
}
