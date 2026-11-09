package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/**
 * TRUSTED_PROXIES vazia no deploy (o compose passa vazio quando a variável do host não existe) chega aqui
 * como internal-proxies="". A documentação do Spring Boot diz que vazio confia em todos os proxies; o
 * Tomcat 11 trata vazio como nenhum. Este teste prende o comportamento seguro: se uma atualização do
 * Tomcat passar a confiar em todos, o X-Forwarded-For forjado volta a escapar do limite e o teste quebra.
 */
@SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks",
        "server.forward-headers-strategy=native",
        "server.tomcat.remoteip.internal-proxies=" })
class RateLimitEmptyTrustedProxiesTest {

    private static final int AUTH_LIMIT_PER_MINUTE = 10;

    @LocalServerPort
    private int port;

    @Test
    void login_emptyTrustedProxies_ignoresTheForwardedForAndKeepsTheLimit() throws Exception {
        for (int attempt = 1; attempt <= AUTH_LIMIT_PER_MINUTE; attempt++) {
            assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "198.51.100." + attempt))
                    .startsWith("HTTP/1.1 200");
        }

        assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "198.51.100.99"))
                .startsWith("HTTP/1.1 429");
    }
}
