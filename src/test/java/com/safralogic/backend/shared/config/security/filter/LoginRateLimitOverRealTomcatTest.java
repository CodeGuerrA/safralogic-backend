package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.autoconfigure.web.embedded.EmbeddedWebServerFactoryCustomizerAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.shared.config.security.SecurityConfig;

/**
 * Limite de login no Tomcat de verdade, com a cadeia de segurança real do projeto (SecurityConfig).
 * O MockMvc monta a cadeia de filtros à mão e não registra os filtros-bean no contêiner de servlet,
 * então não enxerga o defeito: o RateLimitingFilter, por ser @Component, era registrado pelo Spring
 * Boot no contêiner E adicionado de novo na cadeia do Spring Security, e cada requisição gastava
 * duas fichas do mesmo balde (limite efetivo de 5, e não de 10, por minuto).
 */
@SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks")
class LoginRateLimitOverRealTomcatTest {

    private static final int AUTH_LIMIT_PER_MINUTE = 10;

    @LocalServerPort
    private int port;

    @Test
    void login_allowsExactlyTheConfiguredLimit_beforeAnswering429() throws Exception {
        for (int attempt = 1; attempt <= AUTH_LIMIT_PER_MINUTE; attempt++) {
            assertThat(postLogin()).as("tentativa %d de %d", attempt, AUTH_LIMIT_PER_MINUTE)
                    .startsWith("HTTP/1.1 200");
        }

        String overTheLimit = postLogin();

        assertThat(overTheLimit).startsWith("HTTP/1.1 429");
        assertThat(overTheLimit).contains("RATE_LIMIT_EXCEEDED");
    }

    private String postLogin() throws IOException {
        String request = "POST /api/v1/auth/login HTTP/1.1\r\nHost: localhost\r\nContent-Length: 0\r\n"
                + "Connection: close\r\n\r\n";
        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - teste fala só com o Tomcat embutido em localhost, sem dado sensível
        try (Socket socket = new Socket("localhost", port)) {
            OutputStream out = socket.getOutputStream();
            out.write(request.getBytes(StandardCharsets.UTF_8));
            out.flush();
            return readAll(socket.getInputStream());
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream response = new ByteArrayOutputStream();
        in.transferTo(response);
        return response.toString(StandardCharsets.UTF_8);
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ ServletWebServerFactoryAutoConfiguration.class,
            EmbeddedWebServerFactoryCustomizerAutoConfiguration.class, DispatcherServletAutoConfiguration.class,
            WebMvcAutoConfiguration.class, JacksonAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class, SecurityAutoConfiguration.class,
            SecurityFilterAutoConfiguration.class })
    @ComponentScan(basePackageClasses = RateLimitingFilter.class)
    @Import({ SecurityConfig.class, LoginProbeController.class })
    static class LoginRateLimitApp {
    }

    @RestController
    static class LoginProbeController {

        @PostMapping("/api/v1/auth/login")
        String login() {
            return "ok";
        }
    }
}
