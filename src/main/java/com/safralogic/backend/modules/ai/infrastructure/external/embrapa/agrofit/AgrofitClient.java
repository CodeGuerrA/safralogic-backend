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
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto.AgrofitSearchResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Agrofit Client: Integração com a base oficial do MAPA via Embrapa API v1.
 * Focado no fluxo rápido: Cultura -> Alvo -> Recomendações de Bula.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgrofitClient {

    private final RestClient restClient;
    private final AgroApiProperties props;
    private final AgroApiClient agroApiClient;

    private String buildUrl(String path) {
        return props.agrofitBaseUrl() + path;
    }

    /**
     * Busca produtos registrados para Cultura e Alvos Biológicos (Praga/Daninha).
     * O filtro local garante que o registro do produto seja válido para o contexto
     * solicitado.
     */
    public List<AgrofitSearchResponse> searchProdutosFormulados(
            String cultura, String praga, String daninha, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(buildUrl("/produtos-formulados"))
                .queryParam("page", 1);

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

            if (responses == null)
                return List.of();

            return filterLocal(responses, cultura, praga, daninha, limit);
        } catch (Exception e) {
            log.error("AGROFIT products search failed: {}", e.getMessage());
            throw new AiIntegrationException("Falha ao buscar produtos: " + e.getMessage(), e);
        }
    }

    private List<AgrofitSearchResponse> filterLocal(AgrofitSearchResponse[] res, String cult, String prag, String dan,
            int lim) {
        String cL = cult != null ? cult.toLowerCase().trim() : "";
        String pL = prag != null ? prag.toLowerCase().trim() : "";
        String dL = dan != null ? dan.toLowerCase().trim() : "";

        // O filtro varre as 'indicacaoUso' do record AgrofitSearchResponse
        return Arrays.stream(res)
                .filter(p -> p.indicacaoUso() != null && p.indicacaoUso().stream().anyMatch(i -> {
                    // Cultura: Match se vazio ou se record 'cultura' contém o termo
                    boolean cM = cL.isEmpty() || (i.cultura() != null && i.cultura().toLowerCase().contains(cL));

                    // Alvos (Pragas/Daninhas): Busca nas listas de nomes comuns dentro das
                    // indicações
                    boolean hasPraga = i.pragaNomeComum() != null && i.pragaNomeComum().stream()
                            .anyMatch(n -> n != null && n.toLowerCase().contains(pL));
                    boolean hasDaninha = i.pragaNomeComum() != null && i.pragaNomeComum().stream()
                            .anyMatch(n -> n != null && n.toLowerCase().contains(dL));

                    boolean aM = (pL.isEmpty() && dL.isEmpty()) || hasPraga || hasDaninha;

                    return cM && aM;
                }))
                .limit(lim)
                .collect(Collectors.toList());
    }
}
