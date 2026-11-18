package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.AgroApiClient;

/** A busca pagina até 10 vezes; o teto de tempo total impede que isso vire minutos de espera. */
class AgrofitClientBudgetTest {

    private static final String BASE = "http://agrofit.test";

    private final AgroApiProperties props = new AgroApiProperties("http://x", "http://x", BASE, "id",
            "segredo-de-teste", Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ZERO);

    @Test
    void searchWithoutMatches_stopsWhenTheTimeBudgetIsSpent_insteadOfWalkingAllPages() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AgroApiClient token = mock(AgroApiClient.class);
        when(token.getValidToken()).thenReturn("tok");
        AgrofitClient client = new AgrofitClient(builder.build(), props, token);
        // Só a página 1 pode ser pedida: um segundo pedido falharia o teste (nenhum outro esperado).
        server.expect(times(1), requestTo(Matchers.startsWith(BASE + "/produtos-formulados")))
                .andRespond(withSuccess("[{}]", MediaType.APPLICATION_JSON));

        var result = client.searchProdutosFormulados("soja", "ferrugem", null, 5);

        assertThat(result).isEmpty();
        server.verify();
    }
}
