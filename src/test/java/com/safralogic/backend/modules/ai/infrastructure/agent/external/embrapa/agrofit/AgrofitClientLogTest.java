package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturedLogs;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.AgroApiClient;

/** A falha do Agrofit fica no log sem o texto que o terceiro devolveu e sem os termos que o modelo montou. */
class AgrofitClientLogTest {

    @Test
    void failure_logsNeitherTheThirdPartyTextNorTheSearchTerms() {
        AgroApiProperties props = new AgroApiProperties("http://embrapa.test/token", "http://embrapa.test/responde",
                "http://embrapa.test/agrofit", "id", "segredo-de-teste", Duration.ofSeconds(1),
                Duration.ofSeconds(1), Duration.ofSeconds(5));
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer.bindTo(builder).build().expect(anything())
                .andRespond(withServerError().contentType(MediaType.TEXT_PLAIN).body("TEXTO-DO-TERCEIRO jdbc:interno"));
        AgroApiClient token = mock(AgroApiClient.class);
        when(token.getValidToken()).thenReturn("tok");
        String crop = "soja do produtor Joao CPF 123.456.789-09";

        try (CapturedLogs logs = new CapturedLogs()) {
            assertThatThrownBy(() -> new AgrofitClient(builder.build(), props, token)
                    .searchProdutosFormulados(crop, null, null, 3)).isInstanceOf(AiIntegrationException.class);

            assertThat(logs.errors()).isNotEmpty()
                    .allSatisfy(e -> assertThat(e.getFormattedMessage()).doesNotContain("TEXTO-DO-TERCEIRO")
                            .doesNotContain("jdbc").doesNotContain("123.456.789-09"));
        }
    }
}
