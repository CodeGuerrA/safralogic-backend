package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro.RespondeAgro;

/**
 * A mensagem das falhas da Embrapa chega ao usuário do chat (AiIntegrationException é erro de negócio): ela é
 * uma frase fixa, sem o texto devolvido pelo terceiro, e a causa fica encadeada para o log. A consulta que o
 * modelo montou não vai para o log de erro.
 */
class ThirdPartyErrorTextTest {

    private static final String THIRD_PARTY_TEXT = "SEGREDO-DO-TERCEIRO-jdbc:db-interno";

    private final AgroApiProperties props = new AgroApiProperties("http://embrapa.test/token",
            "http://embrapa.test/responde", "http://embrapa.test/agrofit", "id", "segredo-de-teste",
            Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(5));

    private MockRestServiceServer embrapa;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        embrapa = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.build();
    }

    private void embrapaAnswersWithServerError() {
        embrapa.expect(anything())
                .andRespond(withServerError().contentType(MediaType.TEXT_PLAIN).body(THIRD_PARTY_TEXT));
    }

    private static void assertFixedMessageWithChainedCause(Throwable thrown) {
        assertThat(thrown).isInstanceOf(AiIntegrationException.class);
        assertThat(thrown.getMessage()).isNotBlank().doesNotContain("SEGREDO").doesNotContain("jdbc");
        assertThat(thrown.getCause()).isNotNull();
        assertThat(thrown.getCause().getMessage()).contains("SEGREDO-DO-TERCEIRO");
    }

    @Test
    void token_failure_hidesTheThirdPartyTextAndKeepsTheCause() {
        embrapaAnswersWithServerError();
        AgroApiClient client = new AgroApiClient(props, restClient);

        Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(client::getValidToken);

        assertFixedMessageWithChainedCause(thrown);
    }

    @Test
    void respondeAgro_failure_hidesTheThirdPartyTextAndKeepsTheCause() {
        embrapaAnswersWithServerError();
        AgroApiClient token = mock(AgroApiClient.class);
        when(token.getValidToken()).thenReturn("tok");

        Throwable thrown = org.assertj.core.api.Assertions
                .catchThrowable(() -> new RespondeAgro(token, props, restClient).search("calagem", 3));

        assertFixedMessageWithChainedCause(thrown);
    }

    @Test
    void agrofit_failure_hidesTheThirdPartyTextAndKeepsTheCause() {
        embrapaAnswersWithServerError();
        AgroApiClient token = mock(AgroApiClient.class);
        when(token.getValidToken()).thenReturn("tok");

        Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                () -> new AgrofitClient(restClient, props, token).searchProdutosFormulados("soja", null, null, 3));

        assertFixedMessageWithChainedCause(thrown);
    }
}
