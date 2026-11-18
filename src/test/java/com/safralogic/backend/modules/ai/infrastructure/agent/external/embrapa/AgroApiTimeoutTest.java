package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa;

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

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AiConfig;

/**
 * O cliente da Embrapa (token, RespondeAgro e AGROFIT) desiste de um servidor que não responde, em vez
 * de deixar o assistente parado. A AGROFIT usava um RestClient.create(), sem prazo nenhum.
 */
class AgroApiTimeoutTest {

    @Test
    void token_embrapaThatNeverAnswers_failsAtTheReadTimeout() throws Exception {
        // Preso no mesmo 127.0.0.1 do cliente: no endereço curinga, outro programa escutando em 127.0.0.1 na mesma porta
        // recebia a conexão e respondia (um 404 no lugar do prazo esgotado, visto na suíte de 17/11/2026).
        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - servidor mudo em localhost só para medir o timeout; nenhum dado trafega
        try (ServerSocket silentEmbrapa = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            AgroApiProperties props = new AgroApiProperties("http://127.0.0.1:" + silentEmbrapa.getLocalPort() + "/token",
                    "http://127.0.0.1:1", "http://127.0.0.1:1", "id", "segredo-de-teste",
                    Duration.ofSeconds(1), Duration.ofMillis(300), Duration.ofSeconds(30));
            AgroApiClient client = new AgroApiClient(props, new AiConfig().restClient(props));

            assertTimeoutPreemptively(Duration.ofSeconds(5),
                    () -> assertThatThrownBy(client::getValidToken).isInstanceOf(AiIntegrationException.class));
        }
    }

    @Test
    void properties_withoutTheTimeouts_keepAFinitePrazo() {
        AgroApiProperties props = new Binder(new MapConfigurationPropertySource(Map.of("agroapi.token-url", "x")))
                .bindOrCreate("agroapi", AgroApiProperties.class);

        assertThat(props.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(props.readTimeout()).isEqualTo(Duration.ofSeconds(20));
    }
}
