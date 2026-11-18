package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AiConfig;
import com.sun.net.httpserver.HttpServer;

/**
 * O servidor da Embrapa fecha a conexão parada há 3 s sem avisar, e o HttpURLConnection a guardava por 5 s: o POST
 * seguinte ia pela conexão morta e falhava (18/11/2026). O cliente da Embrapa abre uma conexão por pedido.
 */
class AgroApiConnectionReuseTest {

    @Test
    void twoRequestsInARow_openTwoConnections_andAskTheServerToClose() throws Exception {
        Set<Integer> clientPorts = ConcurrentHashMap.newKeySet();
        List<String> connectionHeaders = new CopyOnWriteArrayList<>();
        // Servidor HTTP só em 127.0.0.1, para contar as conexões; nenhum dado real trafega.
        HttpServer embrapa = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        embrapa.createContext("/", exchange -> {
            clientPorts.add(exchange.getRemoteAddress().getPort());
            connectionHeaders.add(String.valueOf(exchange.getRequestHeaders().getFirst("Connection")));
            exchange.getRequestBody().readAllBytes();
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        embrapa.start();
        try {
            String url = "http://127.0.0.1:" + embrapa.getAddress().getPort() + "/_search/template";
            AgroApiProperties props = new AgroApiProperties("http://127.0.0.1:1", url, url, "id", "segredo-de-teste",
                    Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(30));
            RestClient client = new AiConfig().restClient(props);

            for (int i = 0; i < 2; i++) {
                client.post().uri(url).body("{}").retrieve().toBodilessEntity();
            }

            assertThat(clientPorts).hasSize(2);
            assertThat(connectionHeaders).containsExactly("close", "close");
        } finally {
            embrapa.stop(0);
        }
    }
}
