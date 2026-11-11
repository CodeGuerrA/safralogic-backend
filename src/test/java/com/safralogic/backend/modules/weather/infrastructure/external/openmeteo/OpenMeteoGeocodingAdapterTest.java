package com.safralogic.backend.modules.weather.infrastructure.external.openmeteo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.infrastructure.config.OpenMeteoProperties;

/**
 * O geocoding resolve cidade e UF em coordenada. Qualquer falha do provedor (erro HTTP, rede, resposta sem
 * resultado ou com campo faltando) vira "sem coordenada": clima é acessório e nunca pode derrubar o
 * agendamento, nem apontar para um lugar que o provedor não informou. O provedor é um dublê local.
 */
class OpenMeteoGeocodingAdapterTest {

    private static final String UBERLANDIA_MG_AND_PI = """
            {"results":[
              {"name":"Uberlândia","latitude":-5.43,"longitude":-41.9,"admin1":"Piauí","country_code":"BR"},
              {"name":"Uberlândia","latitude":-18.92,"longitude":-48.28,"admin1":"Minas Gerais","country_code":"BR"}
            ]}
            """;

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final OpenMeteoGeocodingAdapter adapter = new OpenMeteoGeocodingAdapter(builder.build(),
            new OpenMeteoProperties("https://provedor.test/v1/forecast", "https://provedor.test/geo", 16, 5, 5, 15));

    private void providerAnswers(ResponseCreator response) {
        server.expect(requestTo(containsString("https://provedor.test/geo"))).andRespond(response);
    }

    @Test
    void homonymousCities_resolveToTheRequestedState() {
        providerAnswers(withSuccess(UBERLANDIA_MG_AND_PI, MediaType.APPLICATION_JSON));

        Optional<Coordinates> coordinates = adapter.findCoordinates("Uberlândia", "MG");

        assertThat(coordinates).contains(new Coordinates(-18.92, -48.28));
    }

    @Test
    void stateGivenByFullName_isAccepted() {
        providerAnswers(withSuccess(UBERLANDIA_MG_AND_PI, MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "Piauí")).contains(new Coordinates(-5.43, -41.9));
    }

    @Test
    void accentedCityName_isEncodedOnlyOnce() {
        server.expect(requestTo(containsString("name=Uberl%C3%A2ndia")))
                .andRespond(withSuccess(UBERLANDIA_MG_AND_PI, MediaType.APPLICATION_JSON));

        adapter.findCoordinates("Uberlândia", "MG");

        server.verify();
    }

    @Test
    void cityOnlyFoundInAnotherState_isNotUsed() {
        providerAnswers(withSuccess(UBERLANDIA_MG_AND_PI, MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "SP")).isEmpty();
    }

    @Test
    void unknownStateOrBlankCity_returnsEmptyWithoutCallingTheProvider() {
        assertThat(adapter.findCoordinates("Uberlândia", "XX")).isEmpty();
        assertThat(adapter.findCoordinates("Uberlândia", null)).isEmpty();
        assertThat(adapter.findCoordinates("  ", "MG")).isEmpty();
        assertThat(adapter.findCoordinates(null, "MG")).isEmpty();

        server.verify();
    }

    @Test
    void responseWithoutResults_isCityNotFound() {
        providerAnswers(withSuccess("{\"generationtime_ms\":0.4}", MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Cidade Inexistente", "MG")).isEmpty();
    }

    @Test
    void emptyBody_isCityNotFound() {
        providerAnswers(withSuccess("", MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).isEmpty();
    }

    @Test
    void candidateWithoutCoordinates_isNotTurnedIntoZeroZero() {
        providerAnswers(withSuccess("""
                {"results":[{"name":"Uberlândia","admin1":"Minas Gerais","country_code":"BR"}]}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).isEmpty();
    }

    @Test
    void candidateWithNullCoordinates_isNotTurnedIntoZeroZero() {
        providerAnswers(withSuccess("""
                {"results":[{"name":"Uberlândia","latitude":null,"longitude":null,
                             "admin1":"Minas Gerais","country_code":"BR"}]}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).isEmpty();
    }

    @Test
    void candidateWithoutAdmin1_isSkipped() {
        providerAnswers(withSuccess("""
                {"results":[
                  {"name":"Uberlândia","latitude":1.0,"longitude":2.0,"country_code":"BR"},
                  {"name":"Uberlândia","latitude":-18.92,"longitude":-48.28,"admin1":"Minas Gerais"}]}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).contains(new Coordinates(-18.92, -48.28));
    }

    @Test
    void httpError_returnsEmpty_insteadOfThrowing() {
        providerAnswers(withServerError());

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).isEmpty();
    }

    @Test
    void networkFailure_returnsEmpty_insteadOfThrowing() {
        providerAnswers(request -> {
            throw new IOException("Read timed out");
        });

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).isEmpty();
    }

    @Test
    void invalidJson_returnsEmpty_insteadOfThrowing() {
        providerAnswers(withSuccess("<html>manutenção</html>", MediaType.APPLICATION_JSON));

        assertThat(adapter.findCoordinates("Uberlândia", "MG")).isEmpty();
    }
}
