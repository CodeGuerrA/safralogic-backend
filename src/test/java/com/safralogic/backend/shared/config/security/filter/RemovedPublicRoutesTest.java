package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/**
 * Rotas que eram públicas sem motivo: o PDF de teste (gerava um documento para quem chamasse, sem
 * login) e um matcher de um controller de MinIO que já não existia, uma porta aberta esperando alguém
 * criar a rota. Sem token, as duas agora respondem 401, como o resto da API.
 */
@SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks")
class RemovedPublicRoutesTest {

    @LocalServerPort
    private int port;

    @Test
    void formerTestPdfRoute_withoutToken_answers401() throws Exception {
        assertThat(RealTomcatHttp.send(port, "GET", "/api/v1/reports/test-pdf", null)).startsWith("HTTP/1.1 401");
    }

    @Test
    void formerMinioTestRoute_withoutToken_answers401() throws Exception {
        assertThat(RealTomcatHttp.send(port, "GET", "/api/v1/test/minio/ping", null)).startsWith("HTTP/1.1 401");
    }
}
