package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrotermos;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.AgroApiClient;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class AgroTermosClient {

    private final AgroApiClient agroApiClient;
    private final AgroApiProperties props;
    private final RestClient restClient;

    public AgroTermosClient(AgroApiClient agroApiClient, AgroApiProperties props,
            RestClient.Builder restClientBuilder) {
        this.agroApiClient = agroApiClient;
        this.props = props;
        this.restClient = restClientBuilder.build();
    }

    /**
     * Consulta de termos e/ou conceitos de forma parcial contendo partes do seu
     * nome (string).
     *
     * @param label String/Nome do termo ou conceito para consulta
     * @param limit Limite máximo de resultados
     */
    public List<JsonNode> termoParcial(String label, int limit) {
        return executeGetList("/termoParcial", "label", label, limit);
    }

    /**
     * Consulta de termos e/ou conceitos e seus relacionamentos com outros termos.
     *
     * @param label String do termo ou conceito para consulta
     * @param limit Limite máximo de resultados
     */
    public List<JsonNode> termoComRelacoes(String label, int limit) {
        return executeGetList("/termoComRelacoes", "label", label, limit);
    }

    /**
     * Método genérico que segue a mesma estrutura implementada no AgrofitClient:
     * - Obtenção de token dinâmico através do agroApiClient
     * - Utilização do UriComponentsBuilder para query params e URL base
     * - Desserializa em array (JsonNode[]) para garantir formato iterável
     * - Tratamento de logs padronizado e limitação do array de retorno (limit)
     * - Lançamento da exceção formatada (AiIntegrationException) em caso de erro
     */
    private List<JsonNode> executeGetList(String path, String paramName, String paramValue, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrotermosBaseUrl() + path);

        if (paramName != null && paramValue != null && !paramValue.isBlank()) {
            uriBuilder.queryParam(paramName, paramValue);
        }

        String url = uriBuilder.toUriString();
        log.debug("AGROTERMOS search: {}", url);

        try {
            var response = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/json")
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROTERMOS API returned error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("AgroTermos API error " + res.getStatusCode() + ": " + body);
                    })
                    .toEntity(String.class);

            String body = response.getBody();

            if (body == null || body.isBlank()) {
                return List.of();
            }

            // Se o corpo começar com <, é um erro de infra/proxy (página HTML/XML)
            if (body.trim().startsWith("<")) {
                log.error("AGROTERMOS response for URL '{}' is unexpectedly HTML: {}", url, body);
                throw new AiIntegrationException(
                        "O servidor da Embrapa retornou uma página HTML/XML em vez de JSON. Isso geralmente indica que o serviço está fora do ar ou o URL mudou.");
            }

            // Tentativa de parsear o body como JsonNode
            JsonNode rootResponse;
            try {
                rootResponse = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body);
            } catch (Exception parseEx) {
                log.error("AGROTERMOS response is not valid JSON for URL '{}'. Body content: {}", url, body);
                throw new AiIntegrationException(
                        "Resposta da AgroAPI não é um JSON válido. Verifique o URL ou se o servidor está retornando um erro não mapeado.");
            }

            if (rootResponse == null) {
                return List.of();
            }

            JsonNode dados = rootResponse.get("dados");

            // termoParcial → dados is an array of term objects
            // termoComRelacoes → dados is a single object {termo:{...}, relacoes:[...]}
            List<JsonNode> resultList = new java.util.ArrayList<>();

            if (dados == null) {
                // no dados key — try root as array
                if (rootResponse.isArray()) {
                    for (JsonNode n : rootResponse) {
                        if (resultList.size() >= limit) break;
                        resultList.add(n);
                    }
                }
            } else if (dados.isArray()) {
                // termoParcial format: dados is directly an array of terms
                for (JsonNode n : dados) {
                    if (resultList.size() >= limit) break;
                    resultList.add(n);
                }
            } else if (dados.isObject()) {
                // termoComRelacoes format: dados is {termo:{...}, relacoes:[...]}
                // Return as single item so the LLM receives the full structure
                resultList.add(dados);
            }

            return resultList;
        } catch (AiIntegrationException e) {
            throw e;
        } catch (Exception e) {
            log.error("AGROTERMOS search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar dados na base AGROTERMOS: " + e.getMessage(), e);
        }
    }
}
