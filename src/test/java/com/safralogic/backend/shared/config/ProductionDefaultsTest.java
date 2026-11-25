package com.safralogic.backend.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * O application.properties é um só para todos os ambientes: o que ele traz de padrão é o que sobe quando
 * alguém esquece uma variável. Segredo não pode ter padrão (a aplicação tem de parar no início), e o que
 * expõe a API ou o estado interno tem de nascer desligado.
 */
class ProductionDefaultsTest {

    private static final Properties PROPERTIES = new Properties();

    @BeforeAll
    static void load() throws IOException {
        try (InputStreamReader reader = new InputStreamReader(
                new FileInputStream("src/main/resources/application.properties"), StandardCharsets.UTF_8)) {
            PROPERTIES.load(reader);
        }
    }

    @Test
    void theKeycloakAdministratorPasswordNeverReachesTheBackend() {
        assertThat(PROPERTIES.stringPropertyNames()).noneMatch(name -> name.startsWith("keycloak.admin-"));
    }

    @Test
    void secretsHaveNoDefaultValue() {
        assertThat(PROPERTIES.getProperty("storage.secret-key")).isEqualTo("${MINIO_SECRET_KEY}");
        assertThat(PROPERTIES.getProperty("app.security.document-pepper")).isEqualTo("${DOCUMENT_PEPPER}");
        assertThat(PROPERTIES.getProperty("spring.datasource.password")).isEqualTo("${SPRING_DATASOURCE_PASSWORD}");
        assertThat(PROPERTIES.getProperty("keycloak.client-secret")).isEqualTo("${KEYCLOAK_CLIENT_SECRET}");
    }

    @Test
    void theApiContractIsNotPublishedUnlessAsked() {
        assertThat(PROPERTIES.getProperty("springdoc.api-docs.enabled")).isEqualTo("${SWAGGER_ENABLED:false}");
        assertThat(PROPERTIES.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("${SWAGGER_ENABLED:false}");
    }

    @Test
    void noOriginIsAllowedUntilSomeoneNamesIt() {
        assertThat(PROPERTIES.getProperty("safralogic.cors.allowed-origins")).isEqualTo("${CORS_ALLOWED_ORIGINS:}");
    }

    @Test
    void thePortalAddressForEmailLinksHasNoDevelopmentDefault() {
        assertThat(PROPERTIES.getProperty("app.web.base-url")).isEqualTo("${WEB_BASE_URL:}");
    }

    @Test
    void healthDetailsAreNotShownToAnonymousCallers() {
        assertThat(PROPERTIES.getProperty("management.endpoint.health.show-details")).isEqualTo("when-authorized");
    }

    @Test
    void sqlAndModelConversationsStayOutOfTheLogByDefault() {
        assertThat(PROPERTIES.getProperty("spring.jpa.show-sql")).isEqualTo("${JPA_SHOW_SQL:false}");
        assertThat(PROPERTIES.getProperty("logging.level.org.springframework.ai.chat.client.ChatClient"))
                .isEqualTo("${AI_CHAT_CLIENT_LOG_LEVEL:INFO}");
    }
}
