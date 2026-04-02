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
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto.*;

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

    /**
     * Busca avançada de produtos formulados por diversos filtros (cultura, praga,
     * ingrediente ativo).
     * É a principal ferramenta de busca para encontrar soluções defensivas.
     */
    public List<AgrofitProdutoResult> search(String cultura, String praga, String ingredienteAtivo,
            String marcaComercial, int limit) {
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
        if (marcaComercial != null && !marcaComercial.isBlank())
            uriBuilder.queryParam("marca_comercial", marcaComercial);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT search: {}", url);

        try {
            AgrofitSearchResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT search error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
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
                    "Verifique se o formato da resposta da Embrapa mudou ou se há campos inconsistentes: "
                    + e.getMessage(), e);
        }
    }

    /**
     * Busca os nomes comuns de pragas (ex: "ferrugem").
     * Ajuda o agente a converter termos populares em identificadores técnicos.
     */
    public List<AgrofitPragaResponse> searchPragasNomeComum(String query, int limit) {
        return searchPragas("/search/pragas-nomes-comuns", query, limit);
    }

    /**
     * Busca os nomes científicos de pragas (ex: "phakopsora").
     * Garante precisão biológica na identificação do alvo.
     */
    public List<AgrofitPragaResponse> searchPragasNomeCientifico(String query, int limit) {
        return searchPragas("/search/pragas-nomes-cientificos", query, limit);
    }

    private List<AgrofitPragaResponse> searchPragas(String path, String query, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + path)
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("q", query);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT pragas search: {}", url);

        try {
            AgrofitPragaResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitPragaResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT pragas search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar pragas na base AGROFIT: " + e.getMessage(), e);
        }
    }

    /**
     * Busca os nomes comuns de plantas daninhas (ex: "buva").
     * Essencial para que o agente recomende herbicidas de forma precisa.
     */
    public List<AgrofitPlantaDaninhaResponse> searchPlantasDaninhas(String query, int limit) {
        return searchPlantasDaninhas("/search/plantas-daninhas-nomes-comuns", query, limit);
    }

    private List<AgrofitPlantaDaninhaResponse> searchPlantasDaninhas(String path, String query, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + path)
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("q", query);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT weeds search: {}", url);

        try {
            AgrofitPlantaDaninhaResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitPlantaDaninhaResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT weeds search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar plantas daninhas na base AGROFIT: " + e.getMessage(), e);
        }
    }

    /**
     * Busca ingredientes ativos (ex: "Glifosato").
     * Fundamental para consultoria técnica sobre rotação de princípios ativos e
     * resistência.
     */
    public List<AgrofitIngredienteAtivoResponse> searchIngredientesAtivos(String query, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/ingredientes-ativos/search")
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("q", query);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT searchIngredientesAtivos: {}", url);

        try {
            AgrofitIngredienteAtivoResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitIngredienteAtivoResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT searchIngredientesAtivos failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar ingredientes ativos na base AGROFIT: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Lista as formulações registradas (ex: "Pó Molhável", "Suspensão
     * Concentrada").
     * Ajuda na orientação sobre preparo de calda e compatibilidade física.
     */
    public List<AgrofitFormulacaoResponse> listFormulacoes(String query) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/formulacoes")
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("q", query);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT listFormulacoes: {}", url);

        try {
            AgrofitFormulacaoResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitFormulacaoResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.asList(responses);
        } catch (Exception e) {
            log.error("AGROFIT listFormulacoes failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar formulações na base AGROFIT: " + e.getMessage(), e);
        }
    }

    /**
     * Lista as classes e categorias agronômicas (ex: "Inseticida", "Fungicida").
     * Permite filtrar as buscas de produtos por tipo de defensivo.
     */
    public List<String> listClassesCategoriasAgronomicas() {
        String token = agroApiClient.getValidToken();
        String url = props.agrofitBaseUrl() + "/search/classes-categorias-agronomicas";
        log.debug("AGROFIT listClassesCategoriasAgronomicas: {}", url);

        try {
            AgrofitClasseCategoriaResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitClasseCategoriaResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .map(AgrofitClasseCategoriaResponse::nome)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT listClassesCategoriasAgronomicas failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar classes agronômicas na base AGROFIT: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Lista todos os modos de ação registrados (ex: "Sistêmico", "Contato").
     * Permite que a IA entenda e explique a estratégia de combate do produto.
     */
    public List<String> listModosAcoes() {
        String token = agroApiClient.getValidToken();
        String url = props.agrofitBaseUrl() + "/modos-acoes";
        log.debug("AGROFIT listModosAcoes: {}", url);

        try {
            AgrofitModoActionResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitModoActionResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .map(AgrofitModoActionResponse::nome)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT listModosAcoes failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar modos de ação na base AGROFIT: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Lista as técnicas de aplicação aceitas (ex: "Aérea", "Terrestre").
     * Fundamental para validar se o produto pode ser aplicado com o equipamento do
     * produtor.
     */
    public List<String> listTecnicasAplicacao() {
        String token = agroApiClient.getValidToken();
        String url = props.agrofitBaseUrl() + "/tecnicas-aplicacoes";
        log.debug("AGROFIT listTecnicasAplicacao: {}", url);

        try {
            AgrofitTecnicaResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitTecnicaResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .map(AgrofitTecnicaResponse::nome)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT listTecnicasAplicacao failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar técnicas de aplicação na base AGROFIT: " + e.getMessage(),
                    e);
        }
    }

    /**
     *
     * Busca os detalhes completos de um produto pelo seu número de registro único.
     * É o endpoint que fornece os links oficiais para Bulas e Rótulos (PDFs).
     */
    public List<AgrofitProdutoResult> findByNumeroRegistro(String numeroRegistro) {
        String token = agroApiClient.getValidToken();

        String url = props.agrofitBaseUrl() + "/produtos-formulados/" + numeroRegistro;
        log.debug("AGROFIT findByNumeroRegistro: {}", url);

        try {
            AgrofitSearchResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitSearchResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .map(this::toResult)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT findByNumeroRegistro failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar detalhes do produto na base AGROFIT: " + e.getMessage(),
                    e);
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
                r.classificacaoAmbiental(),
                r.documentoCadastrado() == null ? List.of()
                        : r.documentoCadastrado().stream()
                                .map(d -> new AgrofitProdutoResult.Documento(d.descricao(), d.tipoDocumento(), d.url()))
                                .collect(Collectors.toList()));
    }

    /**
     * Busca os nomes das culturas registradas (ex: "Soja", "Milho").
     */
    public List<AgrofitCulturaResponse> searchCulturas(String query, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/culturas")
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("nome", query); // Confirmar com a API se usa 'q' ou 'nome', vamos enviar 'nome'
                                                  // conforme spec de pragas

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT culturas search: {}", url);

        try {
            AgrofitCulturaResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitCulturaResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT culturas search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar culturas na base AGROFIT: " + e.getMessage(), e);
        }
    }

    /**
     * Busca as marcas comerciais registradas.
     */
    public List<AgrofitMarcaComercialResponse> searchMarcasComerciais(String query, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/marcas-comerciais")
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("nome", query);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT marcas comerciais search: {}", url);

        try {
            AgrofitMarcaComercialResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitMarcaComercialResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT marcas comerciais search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar marcas comerciais na base AGROFIT: " + e.getMessage(), e);
        }
    }

    /**
     * Busca os titulares de registro (empresas fabricantes/detentoras).
     */
    public List<AgrofitTitularRegistroResponse> searchTitularesRegistros(String query, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/search/titulares-registros")
                .queryParam("page", 1);

        if (query != null && !query.isBlank())
            uriBuilder.queryParam("nome", query);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT titulares registro search: {}", url);

        try {
            AgrofitTitularRegistroResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitTitularRegistroResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT titulares registro search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar titulares de registro na base AGROFIT: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Busca produtos técnicos (moléculas puras não-formuladas).
     */
    public List<AgrofitProdutoTecnicoResult> searchProdutosTecnicos(String ingredienteAtivo, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/search/produtos-tecnicos")
                .queryParam("page", 1);

        if (ingredienteAtivo != null && !ingredienteAtivo.isBlank())
            uriBuilder.queryParam("ingrediente_ativo", ingredienteAtivo);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT produtos tecnicos search: {}", url);

        try {
            AgrofitProdutoTecnicoSearchResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitProdutoTecnicoSearchResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .map(this::toTecnicoResult)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT produtos tecnicos search failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar produtos técnicos na base AGROFIT: " + e.getMessage(), e);
        }
    }

    /**
     * Busca os detalhes completos de um produto técnico pelo número de registro.
     */
    public List<AgrofitProdutoTecnicoResult> findProdutoTecnicoByNumeroRegistro(String numeroRegistro) {
        String token = agroApiClient.getValidToken();

        String url = props.agrofitBaseUrl() + "/produtos-tecnicos/" + numeroRegistro;
        log.debug("AGROFIT findProdutoTecnicoByNumeroRegistro: {}", url);

        try {
            AgrofitProdutoTecnicoSearchResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(org.springframework.http.HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("AGROFIT API error status {}: {}", res.getStatusCode(), body);
                        throw new AiIntegrationException("Agrofit API error " + res.getStatusCode() + ": " + body);
                    })
                    .body(AgrofitProdutoTecnicoSearchResponse[].class);

            if (responses == null)
                return List.of();

            return Arrays.stream(responses)
                    .map(this::toTecnicoResult)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT findProdutoTecnicoByNumeroRegistro failed for URL '{}': {}", url, e.getMessage());
            throw new AiIntegrationException(
                    "Falha ao buscar detalhes do produto técnico na base AGROFIT: " + e.getMessage(), e);
        }
    }

    private AgrofitProdutoTecnicoResult toTecnicoResult(AgrofitProdutoTecnicoSearchResponse r) {
        return new AgrofitProdutoTecnicoResult(
                r.numeroRegistro(),
                r.marcaComercial(),
                r.titularRegistro(),
                r.classeCategoriaAgronomica(),
                r.ingredienteAtivo(),
                r.classificacaoToxicologica(),
                r.classificacaoAmbiental(),
                r.formulacao(),
                r.documentoCadastrado() == null ? List.of()
                        : r.documentoCadastrado().stream()
                                .map(d -> new AgrofitProdutoTecnicoResult.Documento(d.descricao(), d.tipoDocumento(),
                                        d.url()))
                                .collect(Collectors.toList()));
    }
}
