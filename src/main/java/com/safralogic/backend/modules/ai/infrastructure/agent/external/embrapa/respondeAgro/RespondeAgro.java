package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro;

import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.AgroApiClient;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class RespondeAgro {

    private final AgroApiClient agroApiClient;
    private final AgroApiProperties props;
    private final RestClient restClient;

    /** restClient: o cliente da Embrapa, com prazo (AiConfig.restClient). */
    public RespondeAgro(AgroApiClient agroApiClient, AgroApiProperties props, RestClient restClient) {
        this.agroApiClient = agroApiClient;
        this.props = props;
        this.restClient = restClient;
    }

    public List<RespondeAgroApiResult> search(String query, int size) {
        String token = agroApiClient.getValidToken();
        String url = props.baseUrl() + "/_search/template";

        var body = Map.of(
                "id", "query_all",
                "params", Map.of("query_string", query, "size", size, "from", 0));

        try {
            RespondeAgroApiSearchResponse response = restClient.post()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(RespondeAgroApiSearchResponse.class);

            if (response == null || response.hits() == null) {
                return List.of();
            }

            return response.hits().hits().stream()
                    .filter(hit -> hit.source() != null)
                    .map(hit -> {
                        var s = hit.source();
                        String cleanAnswer = s.answer() != null
                                ? s.answer().replaceAll("<[^>]+>", "").trim()
                                : "";
                        return new RespondeAgroApiResult(s.question(), cleanAnswer, s.book(), s.chapter(), s.year(), s.epub(), s.pdf());
                    })
                    .toList();
        } catch (Exception e) {
            // Sem a consulta (o modelo pode ter copiado texto do usuário) e sem a mensagem do terceiro: só a classe.
            log.error("AgroAPI search failed: {}", e.getClass().getSimpleName());
            throw new AiIntegrationException("Falha ao buscar na base RespondeAgro. Tente novamente em instantes.", e);
        }
    }

}
