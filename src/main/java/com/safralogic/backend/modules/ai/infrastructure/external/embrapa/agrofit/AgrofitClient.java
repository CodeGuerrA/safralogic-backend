package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.AgroApiClient;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class AgrofitClient {

    private final AgroApiClient agroApiClient;
    private final AgroApiProperties props;
    private final RestClient restClient;

    public AgrofitClient(AgroApiClient agroApiClient, AgroApiProperties props, RestClient.Builder restClientBuilder) {
        this.agroApiClient = agroApiClient;
        this.props = props;
        this.restClient = restClientBuilder.build();
    }

    public List<AgrofitProdutoResult> search(String cultura, String praga, String ingredienteAtivo, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/search/produtos-formulados")
                .queryParam("page", 1);

        if (cultura != null && !cultura.isBlank())
            uriBuilder.queryParam("cultura", cultura);
        if (praga != null && !praga.isBlank())
            uriBuilder.queryParam("praga_nome_comum", praga);
        if (ingredienteAtivo != null && !ingredienteAtivo.isBlank())
            uriBuilder.queryParam("ingrediente_ativo", ingredienteAtivo);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT search: {}", url);

        try {
            AgrofitSearchResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(AgrofitSearchResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .map(this::toResult)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar ou processar dados da base AGROFIT. " +
                    "Verifique se o formato da resposta da Embrapa mudou ou se há campos inconsistentes: " + e.getMessage(), e);
        }
    }

    private AgrofitProdutoResult toResult(AgrofitSearchResponse r) {
        List<AgrofitProdutoResult.IndicacaoUso> indicacoes = r.indicacaoUso() == null ? List.of()
                : r.indicacaoUso().stream()
                        .map(i -> new AgrofitProdutoResult.IndicacaoUso(i.cultura(), i.pragaNomeComum()))
                        .collect(Collectors.toList());

        return new AgrofitProdutoResult(
                r.numeroRegistro(),
                r.marcaComercial(),
                r.titularRegistro(),
                r.classeCategoriaAgronomica(),
                r.ingredienteAtivo(),
                indicacoes,
                r.classificacaoToxicologica(),
                r.classificacaoAmbiental());
    }
}
