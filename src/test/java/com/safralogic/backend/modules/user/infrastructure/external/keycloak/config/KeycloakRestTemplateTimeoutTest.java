package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

/**
 * O RestTemplate do login, refresh e logout desiste de um Keycloak que aceita a conexão e não responde.
 * Antes era um new RestTemplate(), sem prazo, e este teste ficava parado até o assertTimeoutPreemptively
 * derrubá-lo.
 */
class KeycloakRestTemplateTimeoutTest {

    private static final KeycloakHttpProperties SHORT = new KeycloakHttpProperties(Duration.ofSeconds(1),
            Duration.ofMillis(300));

    @Test
    void restTemplate_keycloakThatNeverAnswers_givesUpAtTheReadTimeout() throws Exception {
        RestTemplate restTemplate = new KeycloakRestTemplateConfig().restTemplate(new RestTemplateBuilder(), SHORT);

        // O sistema operacional completa a conexão pela fila do socket, mas ninguém responde.
        // Preso no mesmo 127.0.0.1 do cliente: no endereço curinga, outro programa escutando em 127.0.0.1 na mesma porta
        // recebia a conexão e respondia (um 404 no lugar do prazo esgotado, visto na suíte de 17/11/2026).
        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - servidor mudo em localhost só para medir o timeout; nenhum dado trafega
        try (ServerSocket silentKeycloak = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            String url = "http://127.0.0.1:" + silentKeycloak.getLocalPort() + "/realms/x/protocol/openid-connect/token";

            // O builder escolhe o cliente HTTP pelo classpath (hoje o Reactor Netty), e cada um lança a sua
            // exceção de prazo; o que importa é desistir como erro de acesso, longe do limite de 5 s.
            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertThatThrownBy(
                    () -> restTemplate.postForEntity(url, null, String.class))
                    .isInstanceOf(ResourceAccessException.class));
        }
    }

    @Test
    void properties_withoutConfiguration_keepAFinitePrazo() {
        KeycloakHttpProperties properties = new Binder(new MapConfigurationPropertySource(Map.of()))
                .bindOrCreate("keycloak.http", KeycloakHttpProperties.class);

        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(3));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(10));
    }
}
