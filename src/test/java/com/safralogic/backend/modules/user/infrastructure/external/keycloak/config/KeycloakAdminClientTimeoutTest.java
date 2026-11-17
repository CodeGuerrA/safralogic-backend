package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;

import com.sun.net.httpserver.HttpServer;

/**
 * Cliente da API de administração do Keycloak (revogar sessões, trocar senha, criar usuário). A
 * biblioteca montava um cliente sem prazo; o KeycloakConfig monta o mesmo cliente, com prazo.
 */
class KeycloakAdminClientTimeoutTest {

    private static final KeycloakHttpProperties SHORT = new KeycloakHttpProperties(Duration.ofSeconds(1),
            Duration.ofMillis(300));

    private static Keycloak adminClientAt(int port) {
        return new KeycloakConfig().keycloakAdminClient(new KeycloakPropertiesClient("http://127.0.0.1:" + port,
                "safralogic-realm", "safralogic-client", "segredo-de-teste"), SHORT);
    }

    @Test
    void adminClient_keycloakThatNeverAnswers_givesUpAtTheReadTimeout() throws Exception {
        // Preso no mesmo 127.0.0.1 do cliente: no endereço curinga, outro programa escutando em 127.0.0.1 na mesma porta
        // recebia a conexão e respondia (um 404 no lugar do prazo esgotado, visto na suíte de 17/11/2026).
        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - servidor mudo em localhost só para medir o timeout; nenhum dado trafega
        try (ServerSocket silentKeycloak = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            try (Keycloak client = adminClientAt(silentKeycloak.getLocalPort())) {
                assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertThatThrownBy(
                        () -> client.tokenManager().getAccessToken())
                        .hasRootCauseInstanceOf(SocketTimeoutException.class));
            }
        }
    }

    @Test
    void adminClient_withTheTimeouts_stillReadsTheKeycloakJson() throws Exception {
        // Trocar o cliente da biblioteca não pode perder o leitor de JSON (JacksonProvider).
        HttpServer keycloak = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        keycloak.createContext("/realms/safralogic-realm/protocol/openid-connect/token", exchange -> {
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
        try (Keycloak client = adminClientAt(keycloak.getAddress().getPort())) {
            assertThat(client.tokenManager().getAccessTokenString()).isEqualTo("token-de-teste");
        } finally {
            keycloak.stop(0);
        }
    }
}
