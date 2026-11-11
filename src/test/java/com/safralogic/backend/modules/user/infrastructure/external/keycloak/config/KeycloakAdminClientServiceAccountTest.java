package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;

import com.sun.net.httpserver.HttpServer;

/**
 * O backend entra na API de administração do Keycloak com a conta de serviço do próprio cliente, no realm
 * da aplicação. Antes entrava com usuário e senha do administrador do realm master, que pode tudo em
 * todos os realms: uma credencial vazada do backend entregava o Keycloak inteiro.
 */
class KeycloakAdminClientServiceAccountTest {

    private static final KeycloakHttpProperties SHORT = new KeycloakHttpProperties(Duration.ofSeconds(1),
            Duration.ofSeconds(2));

    @Test
    void theTokenIsAskedInTheApplicationRealmWithClientCredentials() throws Exception {
        AtomicReference<String> askedPath = new AtomicReference<>();
        AtomicReference<String> askedForm = new AtomicReference<>();
        HttpServer keycloak = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        keycloak.createContext("/", exchange -> {
            askedPath.set(exchange.getRequestURI().getPath());
            askedForm.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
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
        KeycloakPropertiesClient properties = new KeycloakPropertiesClient(
                "http://127.0.0.1:" + keycloak.getAddress().getPort(), "safralogic-realm", "safralogic-client",
                "segredo-de-teste");
        try (Keycloak client = new KeycloakConfig().keycloakAdminClient(properties, SHORT)) {
            client.tokenManager().getAccessTokenString();
        } finally {
            keycloak.stop(0);
        }

        assertThat(askedPath.get()).isEqualTo("/realms/safralogic-realm/protocol/openid-connect/token");
        assertThat(askedForm.get())
                .contains("grant_type=client_credentials")
                .doesNotContain("username=", "password=", "admin-cli");
    }
}
