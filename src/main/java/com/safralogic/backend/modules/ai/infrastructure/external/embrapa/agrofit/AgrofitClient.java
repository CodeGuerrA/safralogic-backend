package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.AgroApiClient;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto.AgrofitSearchResponse;

import lombok.extern.slf4j.Slf4j;

/**
 * Agrofit Client: Integração com a base oficial do MAPA via Embrapa API v1.
 *
 * A API Agrofit ignora os parâmetros nomeCultura/nomeComum server-side e
 * retorna 100 produtos por página em ordem alfabética. A filtragem real é feita
 * localmente via filterLocal(), que verifica os registros de indicacaoUso de
 * cada produto para garantir que apenas produtos registrados para a cultura e
 * alvo informados sejam retornados.
 *
 * Para compensar a paginação alfabética, buscamos múltiplas páginas até
 * atingir o limite solicitado ou esgotar as páginas disponíveis.
 */
@Component
@Slf4j
public class AgrofitClient {

    private static final int MAX_PAGES = 10;

    /** Teto de tempo da busca inteira: cada página pode levar até o timeout de leitura, e são até 10. */
    static final Duration SEARCH_BUDGET = Duration.ofSeconds(30);

    private final RestClient restClient;
    private final AgroApiProperties props;
    private final AgroApiClient agroApiClient;
    private final Duration searchBudget;

    @Autowired
    public AgrofitClient(RestClient restClient, AgroApiProperties props, AgroApiClient agroApiClient) {
        this(restClient, props, agroApiClient, SEARCH_BUDGET);
    }

    AgrofitClient(RestClient restClient, AgroApiProperties props, AgroApiClient agroApiClient,
            Duration searchBudget) {
        this.restClient = restClient;
        this.props = props;
        this.agroApiClient = agroApiClient;
        this.searchBudget = searchBudget;
    }

    private String buildUrl(String path) {
        return props.agrofitBaseUrl() + path;
    }

    /**
     * Busca produtos registrados para Cultura e Alvos Biológicos (Praga/Daninha).
     *
     * Itera páginas da API (max MAX_PAGES) até acumular os resultados filtrados
     * necessários. O filtro local verifica indicacaoUso para garantir que cada
     * produto retornado é registrado exatamente para o contexto solicitado.
     */
    public List<AgrofitSearchResponse> searchProdutosFormulados(
            String cultura, String praga, String daninha, int limit) {
        String token = agroApiClient.getValidToken();
        List<AgrofitSearchResponse> accumulated = new ArrayList<>();
        long deadline = System.nanoTime() + searchBudget.toNanos();

        for (int page = 1; page <= MAX_PAGES; page++) {
            UriComponentsBuilder builder = UriComponentsBuilder
                    .fromUriString(buildUrl("/produtos-formulados"))
                    .queryParam("page", page);

            if (cultura != null && !cultura.isBlank())
                builder.queryParam("nomeCultura", cultura);
            if (praga != null && !praga.isBlank())
                builder.queryParam("nomeComum", praga);
            if (daninha != null && !daninha.isBlank())
                builder.queryParam("nomePlantaDaninha", daninha);

            try {
                AgrofitSearchResponse[] responses = restClient.get()
                        .uri(builder.toUriString())
                        .header("Authorization", "Bearer " + token)
                        .retrieve()
                        .body(AgrofitSearchResponse[].class);

                if (responses == null || responses.length == 0) {
                    log.debug("AGROFIT page {} returned empty — stopping pagination", page);
                    break;
                }

                List<AgrofitSearchResponse> pageMatches = filterLocal(responses, cultura, praga, daninha);
                accumulated.addAll(pageMatches);
                log.debug("AGROFIT page {}: {} total products, {} matched filter (accumulated: {})",
                        page, responses.length, pageMatches.size(), accumulated.size());

                if (accumulated.size() >= limit)
                    break;

                if (System.nanoTime() - deadline >= 0) {
                    log.warn("AGROFIT search stopped after page {}: time budget of {} exhausted ({} matches so far)",
                            page, searchBudget, accumulated.size());
                    break;
                }

            } catch (Exception e) {
                log.error("AGROFIT products search failed on page {}: {}", page, e.getMessage());
                throw new AiIntegrationException("Falha ao buscar produtos: " + e.getMessage(), e);
            }
        }

        return accumulated.stream().limit(limit).toList();
    }

    /**
     * Filtra produtos cujas indicacaoUso contenham a cultura e o alvo
     * (praga ou daninha) informados. Garante que apenas produtos com registro
     * oficial no MAPA para o contexto solicitado sejam retornados.
     */
    private List<AgrofitSearchResponse> filterLocal(AgrofitSearchResponse[] res,
            String cult, String prag, String dan) {
        String cL = cult != null ? cult.toLowerCase().trim() : "";
        String pL = prag != null ? prag.toLowerCase().trim() : "";
        String dL = dan != null ? dan.toLowerCase().trim() : "";

        return Arrays.stream(res)
                .filter(p -> p.indicacaoUso() != null && p.indicacaoUso().stream().anyMatch(i -> {
                    boolean cM = cL.isEmpty()
                            || (i.cultura() != null && i.cultura().toLowerCase().contains(cL));

                    boolean hasPraga = !pL.isEmpty() && i.pragaNomeComum() != null
                            && i.pragaNomeComum().stream()
                                    .anyMatch(n -> n != null && n.toLowerCase().contains(pL));
                    boolean hasDaninha = !dL.isEmpty() && i.pragaNomeComum() != null
                            && i.pragaNomeComum().stream()
                                    .anyMatch(n -> n != null && n.toLowerCase().contains(dL));

                    boolean aM = (pL.isEmpty() && dL.isEmpty()) || hasPraga || hasDaninha;

                    return cM && aM;
                }))
                .toList();
    }
}
