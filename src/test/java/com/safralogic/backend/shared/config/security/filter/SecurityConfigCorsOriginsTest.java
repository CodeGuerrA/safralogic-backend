package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * As origens do CORS vêm da propriedade safralogic.cors.allowed-origins (variável CORS_ALLOWED_ORIGINS),
 * lida pelo SecurityConfig real. O padrão tem de continuar sendo a lista fixa de antes.
 */
class SecurityConfigCorsOriginsTest {

    private static final String JWK = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks";

    private static String allowedOriginFor(CorsConfigurationSource source, String origin) {
        MockHttpServletRequest preflight = new MockHttpServletRequest("OPTIONS", "/api/v1/users");
        preflight.addHeader(HttpHeaders.ORIGIN, origin);
        preflight.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
        CorsConfiguration configuration = source.getCorsConfiguration(preflight);
        return configuration == null ? null : configuration.checkOrigin(origin);
    }

    @Nested
    @SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.NONE)
    @TestPropertySource(locations = "file:src/main/resources/application.properties", properties = JWK)
    class DefaultOrigins {

        @Autowired
        private CorsConfigurationSource source;

        @Test
        void defaultList_allowsEveryLocalDevelopmentOrigin() {
            for (String origin : new String[] { "http://localhost:5173", "http://localhost:3000",
                    "http://localhost:5500", "http://localhost:5501", "http://127.0.0.1:5501",
                    "http://127.0.0.1:5500" }) {
                assertThat(allowedOriginFor(source, origin)).as(origin).isEqualTo(origin);
            }
        }

        @Test
        void defaultList_rejectsOriginOutsideTheList() {
            assertThat(allowedOriginFor(source, "https://app.exemplo.com")).isNull();
        }
    }

    @Nested
    @SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.NONE)
    @TestPropertySource(properties = { JWK,
            "safralogic.cors.allowed-origins= https://app.exemplo.com , ,https://outro.exemplo.com" })
    class OverriddenOrigins {

        @Autowired
        private CorsConfigurationSource source;

        @Test
        void overriddenList_allowsConfiguredOrigins_trimmedAndWithoutBlanks() {
            assertThat(allowedOriginFor(source, "https://app.exemplo.com")).isEqualTo("https://app.exemplo.com");
            assertThat(allowedOriginFor(source, "https://outro.exemplo.com")).isEqualTo("https://outro.exemplo.com");
        }

        @Test
        void overriddenList_rejectsLocalhost() {
            assertThat(allowedOriginFor(source, "http://localhost:5173")).isNull();
        }
    }

    @Nested
    @SpringBootTest(classes = LoginRateLimitOverRealTomcatTest.LoginRateLimitApp.class, webEnvironment = WebEnvironment.NONE)
    @TestPropertySource(properties = { JWK, "safralogic.cors.allowed-origins=" })
    class EmptyOrigins {

        @Autowired
        private CorsConfigurationSource source;

        @Test
        void emptyList_allowsNoOriginAndNeverWildcard() {
            assertThat(allowedOriginFor(source, "http://localhost:5173")).isNull();
            assertThat(allowedOriginFor(source, "https://app.exemplo.com")).isNull();
        }
    }
}
