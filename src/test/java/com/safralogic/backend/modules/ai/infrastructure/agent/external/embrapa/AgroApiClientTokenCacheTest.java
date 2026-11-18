package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;

/** O token da Embrapa é buscado uma vez e reaproveitado, inclusive quando várias threads pedem juntas. */
class AgroApiClientTokenCacheTest {

    private static final String TOKEN_URL = "http://embrapa.test/token";

    private final AgroApiProperties props = new AgroApiProperties(TOKEN_URL, "http://x", "http://x", "id",
            "segredo-de-teste", Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(30));

    @Test
    void validToken_isFetchedOnce_whenManyThreadsAskAtTheSameTime() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(once(), requestTo(TOKEN_URL)).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"tok-1\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        AgroApiClient client = new AgroApiClient(props, builder.build());

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<String> ask = () -> {
                start.await();
                return client.getValidToken();
            };
            results.add(pool.submit(ask));
        }
        start.countDown();

        for (Future<String> result : results) {
            assertThat(result.get()).isEqualTo("tok-1");
        }
        pool.shutdown();
        server.verify();
    }

    @Test
    void tokenNearExpiry_isRenewed() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        // expires_in 30 s: dentro da margem de 60 s, portanto cada pedido busca outro.
        server.expect(requestTo(TOKEN_URL))
                .andRespond(withSuccess("{\"access_token\":\"curto-1\",\"expires_in\":30}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(TOKEN_URL))
                .andRespond(withSuccess("{\"access_token\":\"curto-2\",\"expires_in\":30}", MediaType.APPLICATION_JSON));
        AgroApiClient client = new AgroApiClient(props, builder.build());

        assertThat(client.getValidToken()).isEqualTo("curto-1");
        assertThat(client.getValidToken()).isEqualTo("curto-2");
        server.verify();
    }
}
