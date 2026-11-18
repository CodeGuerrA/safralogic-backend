package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro.RespondeAgro;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/** A consulta que o modelo montou pode trazer texto do usuário: a falha do RespondeAgro não a registra no log. */
class RespondeAgroLogTest {

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("com.safralogic.backend.modules.ai");
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void attachAppender() {
        logs = new ListAppender<>();
        logs.start();
        moduleLogger.addAppender(logs);
    }

    @AfterEach
    void detachAppender() {
        moduleLogger.detachAppender(logs);
    }

    @Test
    void failure_doesNotLogTheQueryTheModelBuilt() {
        AgroApiProperties props = new AgroApiProperties("http://embrapa.test/token", "http://embrapa.test/responde",
                "http://embrapa.test/agrofit", "id", "segredo-de-teste", Duration.ofSeconds(1),
                Duration.ofSeconds(1), Duration.ofSeconds(5));
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer.bindTo(builder).build().expect(anything())
                .andRespond(withServerError().contentType(MediaType.TEXT_PLAIN).body("erro do terceiro"));
        AgroApiClient token = mock(AgroApiClient.class);
        when(token.getValidToken()).thenReturn("tok");
        String query = "produtor Joao CPF 123.456.789-09 calagem";

        assertThatThrownBy(() -> new RespondeAgro(token, props, builder.build()).search(query, 3))
                .isInstanceOf(AiIntegrationException.class);

        assertThat(logs.list).filteredOn(e -> e.getLevel().isGreaterOrEqual(Level.INFO)).isNotEmpty()
                .allSatisfy(e -> assertThat(e.getFormattedMessage()).doesNotContain("123.456.789-09")
                        .doesNotContain("calagem"));
    }
}
