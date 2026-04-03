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

    /**
     * Limite máximo de relacionamentos retornados por termo para evitar explosão de tokens no LLM.
     * Consultas no AgroTermos podem retornar centenas de relações semânticas (sinônimos,
     * hiperônimos, etc), o que inviabiliza o uso direto como ferramenta (tool) de IA.
     */
    private static final int MAX_RELACOES = 20;

    private final AgroApiClient agroApiClient;
    private final AgroApiProperties props;
    private final RestClient restClient;

    /**
     * Construtor com injeção de dependências via Spring.
     * Utiliza RestClient.Builder para permitir customizações globais de timeout e interceptors.
     */
    public AgroTermosClient(AgroApiClient agroApiClient, AgroApiProperties props,
            RestClient.Builder restClientBuilder) {
        this.agroApiClient = agroApiClient;
        this.props = props;
        this.restClient = restClientBuilder.build();
    }

    /**
     * Busca parcial de termos por label (autocomplete/sugestão).
     * Retorna uma lista de termos que contêm o fragmento pesquisado.
     *
     * @param label Fragmento do termo para busca parcial
     * @param limit Limite máximo de resultados sugeridos
     * @return Lista de JsonNodes contendo os termos encontrados
     */
    public List<JsonNode> termoParcial(String label, int limit) {
        return executeGetList("/termoParcial", "label", label, limit);
    }

    /**
     * Consulta profunda de um termo específico e seus relacionamentos semânticos.
     * Este método é crítico para a camada de inteligência agronômica (AgroTermos Semantic Layer),
     * pois permite entender o contexto técnico de um conceito.
     *
     * @param label Termo exato para consulta de relações
     * @param limit Parâmetro de API (limitado internamente por MAX_RELACOES no objeto retornado)
     * @return Lista contendo o objeto do termo com suas relações truncadas
     */
    public List<JsonNode> termoComRelacoes(String label, int limit) {
        return executeGetList("/termoComRelacoes", "label", label, limit);
    }

    /**
     * Motor principal de execução de chamadas para a API AgroTermos.
     * Segue os padrões arquiteturais de resiliência e tratamento de erros do projeto:
     * 1. Obtém token via {@link AgroApiClient} (cacheado internamente).
     * 2. Constrói URL segura via {@link UriComponentsBuilder}.
     * 3. Executa chamada REST com headers de autorização.
     * 4. Valida se a resposta é JSON válido (evitando falhas em proxies que retornam HTML).
     * 5. Normaliza os dados retornados e aplica políticas de economia de tokens (truncamento).
     *
     * @param path Caminho do endpoint (ex: /termoParcial)
     * @param paramName Nome do parâmetro de busca (usualmente 'label')
     * @param paramValue Valor da busca (termo ou fragmento)
     * @param limit Limite bruto de registros (processado conforme formato de resposta)
     * @return Lista normalizada de {@link JsonNode}
     * @throws AiIntegrationException Caso a API retorne erro, HTML inválido ou falha de rede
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

            // Filtro de segurança: se o corpo começa com <, o proxy/servidor retornou erro HTML/XML
            if (body.trim().startsWith("<")) {
                log.error("AGROTERMOS response for URL '{}' is unexpectedly HTML: {}", url, body);
                throw new AiIntegrationException(
                        "O servidor da Embrapa retornou uma página HTML/XML em vez de JSON. Isso geralmente indica falha no serviço ou rota alterada.");
            }

            // Parsing robusto do corpo JSON
            JsonNode rootResponse;
            try {
                rootResponse = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body);
            } catch (Exception parseEx) {
                log.error("AGROTERMOS response is not valid JSON for URL '{}'. Body content: {}", url, body);
                throw new AiIntegrationException(
                        "Resposta da AgroAPI não é um JSON válido. Verifique o URL ou status do servidor da Embrapa.");
            }

            if (rootResponse == null) {
                return List.of();
            }

            JsonNode dados = rootResponse.get("dados");
            List<JsonNode> resultList = new java.util.ArrayList<>();

            // Tratamento polimórfico de acordo com o endpoint:
            // 1. Caso sem a chave 'dados', tenta processar a raiz como array (fallback)
            // 2. Caso 'termoParcial': 'dados' é um array de objetos Termo
            // 3. Caso 'termoComRelacoes': 'dados' é um objeto único {termo:{...}, relacoes:[...]}
            if (dados == null) {
                if (rootResponse.isArray()) {
                    for (JsonNode n : rootResponse) {
                        if (resultList.size() >= limit) break;
                        resultList.add(n);
                    }
                }
            } else if (dados.isArray()) {
                // Formato termoParcial: array direto de termos encontrados
                for (JsonNode n : dados) {
                    if (resultList.size() >= limit) break;
                    resultList.add(n);
                }
            } else if (dados.isObject()) {
                // Formato termoComRelacoes: objeto complexo com relações semânticas
                // APLICAÇÃO DE POLÍTICA DE TOKENS: O array 'relacoes' pode ser imenso (centenas de itens).
                // Truncamos internamente para MAX_RELACOES antes de entregar ao fluxo do LLM.
                JsonNode relacoes = dados.get("relacoes");
                if (relacoes != null && relacoes.isArray() && relacoes.size() > MAX_RELACOES) {
                    com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    com.fasterxml.jackson.databind.node.ObjectNode trimmedDados = dados.deepCopy();
                    com.fasterxml.jackson.databind.node.ArrayNode limitedRelacoes = mapper.createArrayNode();
                    int count = 0;
                    for (JsonNode rel : relacoes) {
                        if (count++ >= MAX_RELACOES) break;
                        limitedRelacoes.add(rel);
                    }
                    trimmedDados.set("relacoes", limitedRelacoes);
                    log.debug("AGROTERMOS relacoes truncadas de {} para {} no termo '{}'", 
                            relacoes.size(), MAX_RELACOES, paramValue);
                    resultList.add(trimmedDados);
                } else {
                    resultList.add(dados);
                }
            }

            return resultList;
        } catch (AiIntegrationException e) {
            throw e;
        } catch (Exception e) {
            log.error("AGROTERMOS integration failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha na integração semântica com AGROTERMOS: " + e.getMessage(), e);
        }
    }
}
