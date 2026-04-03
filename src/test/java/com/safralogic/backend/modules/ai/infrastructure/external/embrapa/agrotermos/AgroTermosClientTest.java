package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrotermos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.AgroApiClient;

@ExtendWith(MockitoExtension.class)
class AgroTermosClientTest {

    @Mock
    private AgroApiClient agroApiClient;

    @Mock
    private AgroApiProperties props;

    private AgroTermosClient agroTermosClient;
    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        
        when(props.agrotermosBaseUrl()).thenReturn("https://api.test/agrotermos/v1");
        
        agroTermosClient = new AgroTermosClient(agroApiClient, props, builder);
    }

    @Test
    @DisplayName("Deve buscar termos parciais com sucesso")
    void deveBuscarTermoParcialComSucesso() {
        // GIVEN
        String label = "soja";
        String token = "fake-token";
        String jsonResponse = """
            {
                "dados": [
                    {"id": 1, "label": "Soja"},
                    {"id": 2, "label": "Ferrugem da Soja"}
                ]
            }
            """;
        
        when(agroApiClient.getValidToken()).thenReturn(token);
        
        mockServer.expect(requestTo("https://api.test/agrotermos/v1/termoParcial?label=soja"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        // WHEN
        List<JsonNode> result = agroTermosClient.termoParcial(label, 10);

        // THEN
        assertThat(result).hasSize(2);
        assertThat(result.get(0).get("label").asText()).isEqualTo("Soja");
        mockServer.verify();
    }

    @Test
    @DisplayName("Deve truncar relações quando exceder o limite de MAX_RELACOES")
    void deveTruncarRelacoesQuandoExcederLimite() {
        // GIVEN
        String label = "Praga";
        String token = "fake-token";
        
        // Criar um JSON com 25 relações (MAX_RELACOES é 20)
        StringBuilder relacoesJson = new StringBuilder("[");
        for (int i = 1; i <= 25; i++) {
            relacoesJson.append("{\"id\": ").append(i).append(", \"tipo\": \"sinonimo\"}");
            if (i < 25) relacoesJson.append(",");
        }
        relacoesJson.append("]");

        String jsonResponse = String.format("""
            {
                "dados": {
                    "termo": {"id": 100, "label": "Praga"},
                    "relacoes": %s
                }
            }
            """, relacoesJson.toString());

        when(agroApiClient.getValidToken()).thenReturn(token);
        
        mockServer.expect(requestTo("https://api.test/agrotermos/v1/termoComRelacoes?label=Praga"))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        // WHEN
        List<JsonNode> result = agroTermosClient.termoComRelacoes(label, 1);

        // THEN
        assertThat(result).hasSize(1);
        JsonNode dados = result.get(0);
        assertThat(dados.get("relacoes")).hasSize(20); // Deve ser truncado para o MAX_RELACOES
        mockServer.verify();
    }

    @Test
    @DisplayName("Deve lançar AiIntegrationException quando o servidor retornar HTML")
    void deveLancarExcecaoQuandoRetornarHTML() {
        // GIVEN
        String label = "erro";
        String htmlResponse = "<html><body>Error</body></html>";
        
        when(agroApiClient.getValidToken()).thenReturn("token");
        
        mockServer.expect(requestTo("https://api.test/agrotermos/v1/termoParcial?label=erro"))
                .andRespond(withSuccess(htmlResponse, MediaType.TEXT_HTML));

        // WHEN & THEN
        assertThatThrownBy(() -> agroTermosClient.termoParcial(label, 10))
                .isInstanceOf(AiIntegrationException.class)
                .hasMessageContaining("página HTML/XML");
    }
}
