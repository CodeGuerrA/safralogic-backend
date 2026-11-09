package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/**
 * Cliente que fala direto com a API (nenhum proxy confiável no caminho) e inventa um X-Forwarded-For
 * por tentativa. Antes, o filtro lia o cabeçalho e cada IP inventado ganhava um balde novo: a força
 * bruta no login não tinha limite. Agora o cabeçalho de quem não é proxy confiável é ignorado.
 *
 * O teste conecta por 127.0.0.1, que o padrão do Tomcat trata como proxy; por isso a lista de proxies
 * confiáveis aqui é um endereço que nunca conecta, e o localhost passa a ser um cliente comum.
 */
@SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks",
        "server.forward-headers-strategy=native",
        "server.tomcat.remoteip.internal-proxies=10\\.255\\.255\\.254" })
class RateLimitForgedForwardedForTest {

    private static final int AUTH_LIMIT_PER_MINUTE = 10;

    @LocalServerPort
    private int port;

    @Test
    void login_withADifferentForgedForwardedForEachTime_isStillLimitedByTheRealAddress() throws Exception {
        for (int attempt = 1; attempt <= AUTH_LIMIT_PER_MINUTE; attempt++) {
            assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "198.51.100." + attempt))
                    .as("tentativa %d de %d", attempt, AUTH_LIMIT_PER_MINUTE)
                    .startsWith("HTTP/1.1 200");
        }

        String overTheLimit = RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "198.51.100.99");

        assertThat(overTheLimit).startsWith("HTTP/1.1 429");
        assertThat(overTheLimit).contains("RATE_LIMIT_EXCEEDED");
    }
}
