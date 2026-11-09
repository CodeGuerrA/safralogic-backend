package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/**
 * A API atrás de um proxy confiável (o padrão do Tomcat confia em redes privadas e no localhost, por
 * onde este teste conecta). O Tomcat troca o endereço da conexão pelo do cliente que o proxy anotou.
 * Assim, cada cliente tem o seu balde, e não um balde só para todos que passam pelo proxy.
 */
@SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks",
        "server.forward-headers-strategy=native" })
class RateLimitBehindTrustedProxyTest {

    private static final int AUTH_LIMIT_PER_MINUTE = 10;

    @LocalServerPort
    private int port;

    @Test
    void login_eachClientBehindTheProxy_hasItsOwnBucket() throws Exception {
        for (int attempt = 1; attempt <= AUTH_LIMIT_PER_MINUTE; attempt++) {
            assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "203.0.113.10"))
                    .startsWith("HTTP/1.1 200");
        }
        assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "203.0.113.10"))
                .startsWith("HTTP/1.1 429");

        assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "203.0.113.11"))
                .as("outro cliente atrás do mesmo proxy não paga pelo primeiro")
                .startsWith("HTTP/1.1 200");
    }

    @Test
    void login_forgedAddressToTheLeftOfTheProxyChain_isIgnored() throws Exception {
        // O cliente escreve um IP qualquer; o proxy acrescenta o endereço real à direita. O Tomcat lê
        // a cadeia da direita para a esquerda e para no primeiro endereço que não é proxy confiável.
        for (int attempt = 1; attempt <= AUTH_LIMIT_PER_MINUTE; attempt++) {
            assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login",
                    "198.51.100." + attempt + ", 203.0.113.20"))
                    .startsWith("HTTP/1.1 200");
        }

        assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/auth/login", "198.51.100.99, 203.0.113.20"))
                .startsWith("HTTP/1.1 429");
    }

    @Test
    void loginWithAnEncodedLetter_isCountedInTheLoginBucket_notInTheGeneralOne() throws Exception {
        // %61 é "a": o Tomcat entrega o caminho cru e o Spring decodifica e roteia para o login. Medido antes
        // do conserto: 12 de 12 passavam, porque o balde saía do caminho cru e caía no geral (300 por minuto).
        for (int attempt = 1; attempt <= AUTH_LIMIT_PER_MINUTE; attempt++) {
            assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/%61uth/login", "203.0.113.30"))
                    .startsWith("HTTP/1.1 200");
        }

        assertThat(RealTomcatHttp.send(port, "POST", "/api/v1/%61uth/login", "203.0.113.30"))
                .startsWith("HTTP/1.1 429");
    }
}
