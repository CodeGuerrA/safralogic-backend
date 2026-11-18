package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.AgroApiClient;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.dto.AgrofitSearchResponse;

/**
 * A API do AGROFIT ignora o filtro de cultura e de alvo e devolve 100 produtos por página em ordem alfabética;
 * quem filtra é o cliente. Aqui a resposta é um dublê HTTP e o que se confere é a regra do filtro.
 */
class AgrofitClientFilterTest {

    private static final String BASE = "http://agrofit.test";

    private final AgroApiProperties props = new AgroApiProperties("http://x", "http://x", BASE, "id",
            "segredo-de-teste", Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(30));

    private static final String SOY_RUST = product("1", "Soja", "Ferrugem-asiática");
    private static final String CORN_RUST = product("2", "Milho", "Ferrugem-asiática");
    private static final String SOY_CATERPILLAR = product("3", "Soja", "Lagarta-da-soja");
    private static final String SOY_WEED = product("4", "Soja", "Buva");
    private static final String NO_USE = "{\"numero_registro\":\"5\"}";
    /** Soja só tem lagarta e milho só tem ferrugem: a cultura e o alvo têm de ser da MESMA indicação. */
    private static final String MIXED = "{\"numero_registro\":\"6\",\"indicacao_uso\":["
            + "{\"cultura\":\"Milho\",\"praga_nome_comum\":[\"Ferrugem-asiática\"]},"
            + "{\"cultura\":\"Soja\",\"praga_nome_comum\":[\"Lagarta-da-soja\"]}]}";

    private static String product(String registration, String crop, String pest) {
        return "{\"numero_registro\":\"" + registration + "\",\"indicacao_uso\":[{\"cultura\":\"" + crop
                + "\",\"praga_nome_comum\":[\"" + pest + "\"]}]}";
    }

    private List<String> search(String crop, String pest, String weed) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AgroApiClient token = mock(AgroApiClient.class);
        when(token.getValidToken()).thenReturn("tok");
        AgrofitClient client = new AgrofitClient(builder.build(), props, token);

        String all = "[" + String.join(",", SOY_RUST, CORN_RUST, SOY_CATERPILLAR, SOY_WEED, NO_USE, MIXED) + "]";
        server.expect(manyTimes(), requestTo(Matchers.containsString("page=1")))
                .andRespond(withSuccess(all, MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(Matchers.containsString("page=2")))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        return client.searchProdutosFormulados(crop, pest, weed, 10).stream()
                .map(AgrofitSearchResponse::numeroRegistro).toList();
    }

    @Test
    void cropAndPest_keepOnlyProductsRegisteredForBothInTheSameIndication() {
        assertThat(search("soja", "ferrugem", null)).containsExactly("1");
    }

    @Test
    void matching_ignoresCaseAndSurroundingSpaces_andAcceptsPartialNames() {
        assertThat(search("  SOJA ", " Ferrugem ", null)).containsExactly("1");
    }

    @Test
    void weed_isMatchedAgainstTheSameCommonNameList() {
        assertThat(search("soja", null, "buva")).containsExactly("4");
    }

    @Test
    void cropOnly_keepsEveryProductRegisteredForTheCrop() {
        assertThat(search("soja", null, null)).containsExactly("1", "3", "4", "6");
    }

    @Test
    void productWithoutIndications_isNeverReturned() {
        assertThat(search(null, null, null)).doesNotContain("5");
    }

    @Test
    void cropWithoutAnyProduct_returnsEmpty() {
        assertThat(search("café", "ferrugem", null)).isEmpty();
    }
}
