# AGROFIT Integration Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Adicionar `AgrofitTools` como segundo `@Tool` no agente de IA, permitindo ao LLM consultar o registro oficial de defensivos agrícolas do MAPA (AGROFIT) para responder "quais produtos estão registrados para esta praga/cultura".

**Architecture:** Segue exatamente o padrão do `RespondeAgro`: cliente HTTP (`AgrofitClient`) que usa o `AgroApiClient` existente para OAuth2, DTOs de mapeamento JSON, e uma classe `@Tool` registrada no `AiConfig`. O LLM decide qual tool chamar baseado na descrição — RespondeAgro para conhecimento técnico, AGROFIT para produtos registrados.

**Tech Stack:** Java 21, Spring AI 1.1.3, RestClient, JUnit 5, Mockito, Maven

---

### Task 1: Adicionar `agrofitBaseUrl` em `AgroApiProperties`

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AgroApiProperties.java`
- Modify: `src/main/resources/application.properties`
- Test: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/AgroApiClientTest.java`

**Contexto:** `AgroApiProperties` é um record com `@ConfigurationProperties(prefix = "agroapi")`. Precisa de um novo campo para a base URL do AGROFIT (`https://api.cnptia.embrapa.br/agrofit/v1`), que é diferente do RespondeAgro (`/respondeagro/v1`).

**Step 1: Modificar o record `AgroApiProperties`**

```java
@ConfigurationProperties(prefix = "agroapi")
public record AgroApiProperties(
        String tokenUrl,
        String baseUrl,
        String agrofitBaseUrl,
        String clientId,
        String clientSecret
) {}
```

**Step 2: Adicionar a propriedade em `application.properties`**

Adicionar após a linha `agroapi.base-url=...`:
```properties
agroapi.agrofit-base-url=https://api.cnptia.embrapa.br/agrofit/v1
```

**Step 3: Rodar os testes existentes para garantir que nada quebrou**

```bash
./mvnw test -pl . -Dtest="AgroApiClientTest,RespondeAgroApiToolsTest" -q
```
Expected: BUILD SUCCESS (o record ainda funciona, o novo campo tem default null)

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AgroApiProperties.java \
        src/main/resources/application.properties
git commit -m "feat(ai): add agrofitBaseUrl to AgroApiProperties"
```

---

### Task 2: Criar DTOs de resposta da AGROFIT API

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/AgrofitSearchResponse.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/AgrofitProdutoResult.java`

**Contexto:** A API AGROFIT `GET /search/produtos-formulados` retorna um array JSON direto (não tem wrapper com `hits`). Cada item tem: `numero_registro`, `marca_comercial` (lista), `titular_registro`, `classe_categoria_agronomica` (lista), `ingrediente_ativo` (lista), `indicacao_uso` (lista de objetos com `cultura` e `praga_nome_comum`), `classificacao_toxicologica`, `classificacao_ambiental`.

Exemplo de resposta real:
```json
[
  {
    "numero_registro": "5810",
    "marca_comercial": ["Flexin"],
    "titular_registro": "Prentiss Química Ltda.",
    "classe_categoria_agronomica": ["Fungicida"],
    "ingrediente_ativo": ["flutriafol (triazol) (125 g/L)"],
    "indicacao_uso": [
      {"cultura": "Soja", "praga_nome_cientifico": "Cercospora kikuchii", "praga_nome_comum": ["Mancha-parda"]}
    ],
    "classificacao_toxicologica": "Categoria 4 - Produto Pouco Tóxico",
    "classificacao_ambiental": "II - Produto Muito Perigoso ao Meio Ambiente"
  }
]
```

**Step 1: Criar `AgrofitProdutoResult.java` (record limpo para o Tool)**

```java
package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import java.util.List;

public record AgrofitProdutoResult(
        String numeroRegistro,
        List<String> marcaComercial,
        String titularRegistro,
        List<String> classeCategoriaAgronomica,
        List<String> ingredienteAtivo,
        List<IndicacaoUso> indicacaoUso,
        String classificacaoToxicologica,
        String classificacaoAmbiental
) {
    public record IndicacaoUso(String cultura, List<String> pragaNomeComum) {}
}
```

**Step 2: Criar `AgrofitSearchResponse.java` (mapeamento do JSON da API)**

```java
package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgrofitSearchResponse(
        @JsonProperty("numero_registro") String numeroRegistro,
        @JsonProperty("marca_comercial") List<String> marcaComercial,
        @JsonProperty("titular_registro") String titularRegistro,
        @JsonProperty("classe_categoria_agronomica") List<String> classeCategoriaAgronomica,
        @JsonProperty("ingrediente_ativo") List<String> ingredienteAtivo,
        @JsonProperty("indicacao_uso") List<IndicacaoUsoJson> indicacaoUso,
        @JsonProperty("classificacao_toxicologica") String classificacaoToxicologica,
        @JsonProperty("classificacao_ambiental") String classificacaoAmbiental
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record IndicacaoUsoJson(
            @JsonProperty("cultura") String cultura,
            @JsonProperty("praga_nome_comum") List<String> pragaNomeComum
    ) {}
}
```

**Step 3: Compilar para garantir que os records estão corretos**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/
git commit -m "feat(ai): add AGROFIT response DTOs"
```

---

### Task 3: Criar `AgrofitClient` com teste (TDD)

**Files:**
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/AgrofitClientTest.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/AgrofitClient.java`

**Contexto:** Segue o padrão de `RespondeAgro`. Usa `AgroApiClient.getValidToken()` para auth e `RestClient` para HTTP. O endpoint é `GET {agrofitBaseUrl}/search/produtos-formulados` com query params opcionais. A API retorna array de `AgrofitSearchResponse[]` — deserializar direto.

**Step 1: Escrever o teste que falha**

```java
package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.AgroApiClient;

@ExtendWith(MockitoExtension.class)
class AgrofitClientTest {

    @Mock private AgroApiClient agroApiClient;
    @Mock private RestClient restClient;
    @Mock private RestClient.RequestHeadersUriSpec<?> uriSpec;
    @Mock private RestClient.RequestHeadersSpec<?> headersSpec;
    @Mock private RestClient.ResponseSpec responseSpec;

    private AgrofitClient agrofitClient;

    @BeforeEach
    void setUp() {
        AgroApiProperties props = new AgroApiProperties(
                "https://api.cnptia.embrapa.br/token",
                "https://api.cnptia.embrapa.br/respondeagro/v1",
                "https://api.cnptia.embrapa.br/agrofit/v1",
                "client-id",
                "client-secret");
        agrofitClient = new AgrofitClient(agroApiClient, props, restClient);
    }

    @Test
    @DisplayName("Deve retornar lista vazia quando API não retorna resultados")
    void should_return_empty_list_when_api_returns_null() {
        when(agroApiClient.getValidToken()).thenReturn("test-token");
        when(restClient.get()).thenReturn((RestClient.RequestHeadersUriSpec) uriSpec);
        when(uriSpec.uri(anyString())).thenReturn((RestClient.RequestHeadersSpec) headersSpec);
        when(headersSpec.header(anyString(), anyString())).thenReturn((RestClient.RequestHeadersSpec) headersSpec);
        when(headersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(any(Class.class))).thenReturn(null);

        List<AgrofitProdutoResult> results = agrofitClient.search("Soja", null, null, 5);

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("Deve mapear resposta da API para AgrofitProdutoResult")
    void should_map_api_response_to_result() {
        AgrofitSearchResponse response = new AgrofitSearchResponse(
                "5810",
                List.of("Flexin"),
                "Prentiss Química Ltda.",
                List.of("Fungicida"),
                List.of("flutriafol (triazol) (125 g/L)"),
                List.of(new AgrofitSearchResponse.IndicacaoUsoJson("Soja", List.of("Mancha-parda"))),
                "Categoria 4 - Produto Pouco Tóxico",
                "II - Produto Muito Perigoso ao Meio Ambiente");

        when(agroApiClient.getValidToken()).thenReturn("test-token");
        when(restClient.get()).thenReturn((RestClient.RequestHeadersUriSpec) uriSpec);
        when(uriSpec.uri(anyString())).thenReturn((RestClient.RequestHeadersSpec) headersSpec);
        when(headersSpec.header(anyString(), anyString())).thenReturn((RestClient.RequestHeadersSpec) headersSpec);
        when(headersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(any(Class.class))).thenReturn(new AgrofitSearchResponse[]{response});

        List<AgrofitProdutoResult> results = agrofitClient.search("Soja", null, null, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).numeroRegistro()).isEqualTo("5810");
        assertThat(results.get(0).marcaComercial()).containsExactly("Flexin");
        assertThat(results.get(0).indicacaoUso()).hasSize(1);
        assertThat(results.get(0).indicacaoUso().get(0).cultura()).isEqualTo("Soja");
    }
}
```

**Step 2: Rodar o teste para confirmar que falha (classe não existe)**

```bash
./mvnw test -Dtest="AgrofitClientTest" -q 2>&1 | tail -5
```
Expected: FAIL — `AgrofitClient` não encontrado

**Step 3: Implementar `AgrofitClient.java`**

```java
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

    // Constructor for tests
    AgrofitClient(AgroApiClient agroApiClient, AgroApiProperties props, RestClient restClient) {
        this.agroApiClient = agroApiClient;
        this.props = props;
        this.restClient = restClient;
    }

    public List<AgrofitProdutoResult> search(String cultura, String praga, String ingredienteAtivo, int limit) {
        String token = agroApiClient.getValidToken();

        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(props.agrofitBaseUrl() + "/search/produtos-formulados")
                .queryParam("page", 1);

        if (cultura != null && !cultura.isBlank()) uriBuilder.queryParam("cultura", cultura);
        if (praga != null && !praga.isBlank()) uriBuilder.queryParam("praga_nome_comum", praga);
        if (ingredienteAtivo != null && !ingredienteAtivo.isBlank()) uriBuilder.queryParam("ingrediente_ativo", ingredienteAtivo);

        String url = uriBuilder.toUriString();
        log.debug("AGROFIT search: {}", url);

        try {
            AgrofitSearchResponse[] responses = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(AgrofitSearchResponse[].class);

            if (responses == null) return List.of();

            return Arrays.stream(responses)
                    .limit(limit)
                    .map(this::toResult)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("AGROFIT search failed: {}", e.getMessage());
            throw new AiIntegrationException("Falha ao buscar na base AGROFIT: " + e.getMessage(), e);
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
```

**Step 4: Rodar o teste para confirmar que passa**

```bash
./mvnw test -Dtest="AgrofitClientTest" -q
```
Expected: BUILD SUCCESS — 2 tests passed

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/ \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/external/embrapa/agrofit/
git commit -m "feat(ai): implement AgrofitClient with HTTP search and mapping"
```

---

### Task 4: Criar `AgrofitTools` com teste (TDD)

**Files:**
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgrofitToolsTest.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgrofitTools.java`

**Contexto:** Segue o padrão de `RespondeAgroApiTools`. O método `@Tool` recebe parâmetros opcionais que o LLM preenche. Formata a resposta como texto estruturado para o LLM processar. Usa `ToolCallEventBus` para emitir eventos de progresso.

**Step 1: Escrever os testes que falham**

```java
package com.safralogic.backend.modules.ai.infrastructure.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitProdutoResult;

@ExtendWith(MockitoExtension.class)
class AgrofitToolsTest {

    @Mock private AgrofitClient agrofitClient;
    @Mock private ToolCallEventBus toolCallEventBus;
    @InjectMocks private AgrofitTools agrofitTools;

    @Test
    @DisplayName("Deve formatar produto encontrado em texto estruturado para o LLM")
    void should_format_product_as_structured_text() {
        AgrofitProdutoResult produto = new AgrofitProdutoResult(
                "5810",
                List.of("Flexin"),
                "Prentiss Química Ltda.",
                List.of("Fungicida"),
                List.of("flutriafol (triazol) (125 g/L)"),
                List.of(new AgrofitProdutoResult.IndicacaoUso("Soja", List.of("Mancha-parda", "Septoriose"))),
                "Categoria 4 - Produto Pouco Tóxico",
                "II - Produto Muito Perigoso ao Meio Ambiente");

        when(agrofitClient.search(anyString(), isNull(), isNull(), anyInt()))
                .thenReturn(List.of(produto));

        String result = agrofitTools.searchProdutosFormulados("Soja", null, null);

        assertThat(result).contains("REGISTRO: 5810");
        assertThat(result).contains("MARCA: Flexin");
        assertThat(result).contains("CLASSE: Fungicida");
        assertThat(result).contains("INGREDIENTE_ATIVO: flutriafol");
        assertThat(result).contains("CULTURA: Soja");
        assertThat(result).contains("PRAGAS: Mancha-parda, Septoriose");
        assertThat(result).contains("TOXICOLOGIA: Categoria 4");
    }

    @Test
    @DisplayName("Deve retornar mensagem NO_RESULTS quando nenhum produto é encontrado")
    void should_return_no_results_message_when_empty() {
        when(agrofitClient.search(any(), any(), any(), anyInt())).thenReturn(List.of());

        String result = agrofitTools.searchProdutosFormulados("CulturaInexistente", null, null);

        assertThat(result).contains("NO_RESULTS");
    }
}
```

**Step 2: Rodar para confirmar que falha**

```bash
./mvnw test -Dtest="AgrofitToolsTest" -q 2>&1 | tail -5
```
Expected: FAIL — `AgrofitTools` não encontrado

**Step 3: Implementar `AgrofitTools.java`**

```java
package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitProdutoResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgrofitTools {

    private static final int MAX_RESULTS = 5;

    private final AgrofitClient agrofitClient;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Search AGROFIT — Brazil's official pesticide registry (MAPA). "
            + "Use when the user asks: which pesticides/defensivos are registered for a crop or pest, "
            + "what commercial brands are allowed, active ingredients, toxicology classification, "
            + "or whether a specific product is legally registered. "
            + "Parameters: cultura (e.g. 'Soja', 'Milho', 'Tomate'), "
            + "praga (pest common name, e.g. 'ferrugem', 'mosca branca'), "
            + "ingredienteAtivo (e.g. 'glifosato', 'flutriafol') — all optional but provide at least one. "
            + "NEVER answer pesticide registration questions from your own knowledge. Always call this tool.")
    public String searchProdutosFormulados(String cultura, String praga, String ingredienteAtivo, ToolContext toolContext) {
        log.debug("AGROFIT search — cultura: {}, praga: {}, ingrediente: {}", cultura, praga, ingredienteAtivo);

        String requestId = extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchProdutosFormulados\"}");

        try {
            List<AgrofitProdutoResult> results = agrofitClient.search(cultura, praga, ingredienteAtivo, MAX_RESULTS);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
                return "NO_RESULTS: No registered products found in AGROFIT for the given criteria.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Registered products from AGROFIT (MAPA — official Brazil pesticide registry):\n\n");

            for (int i = 0; i < results.size(); i++) {
                AgrofitProdutoResult p = results.get(i);
                sb.append("--- Product [").append(i + 1).append("] ---\n");
                sb.append("REGISTRO: ").append(p.numeroRegistro()).append("\n");
                sb.append("MARCA: ").append(String.join(", ", p.marcaComercial())).append("\n");
                sb.append("TITULAR: ").append(p.titularRegistro()).append("\n");
                sb.append("CLASSE: ").append(String.join(", ", p.classeCategoriaAgronomica())).append("\n");
                sb.append("INGREDIENTE_ATIVO: ").append(String.join(", ", p.ingredienteAtivo())).append("\n");
                sb.append("TOXICOLOGIA: ").append(p.classificacaoToxicologica()).append("\n");
                sb.append("CLASSIFICACAO_AMBIENTAL: ").append(p.classificacaoAmbiental()).append("\n");

                if (p.indicacaoUso() != null && !p.indicacaoUso().isEmpty()) {
                    sb.append("INDICACOES_DE_USO:\n");
                    for (AgrofitProdutoResult.IndicacaoUso uso : p.indicacaoUso()) {
                        String pragas = uso.pragaNomeComum() != null
                                ? uso.pragaNomeComum().stream().collect(Collectors.joining(", "))
                                : "";
                        sb.append("  CULTURA: ").append(uso.cultura()).append(" | PRAGAS: ").append(pragas).append("\n");
                    }
                }
                sb.append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchProdutosFormulados\"}");
            throw e;
        }
    }

    // Overload sem ToolContext para facilitar testes unitários
    public String searchProdutosFormulados(String cultura, String praga, String ingredienteAtivo) {
        return searchProdutosFormulados(cultura, praga, ingredienteAtivo, null);
    }

    private String extractRequestId(ToolContext toolContext) {
        if (toolContext == null) return null;
        Object id = toolContext.getContext().get("requestId");
        return id instanceof String s ? s : null;
    }
}
```

**Step 4: Rodar os testes para confirmar que passam**

```bash
./mvnw test -Dtest="AgrofitToolsTest" -q
```
Expected: BUILD SUCCESS — 2 tests passed

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgrofitTools.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgrofitToolsTest.java
git commit -m "feat(ai): implement AgrofitTools @Tool with structured output for LLM"
```

---

### Task 5: Registrar `AgrofitTools` no `AiConfig`

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`

**Contexto:** `AgrofitTools` precisa ser adicionada ao `chatAgent` (chat geral agronômico) e ao `toolsAgent` (agente com tools para criação de produtores/fazendas + perguntas agronômicas). O `routerAgent`, `ocrAgent`, `normalizationAgent` e os agentes de classificação de contexto NÃO recebem tools — eles apenas classificam texto.

**Step 1: Adicionar `AgrofitTools` nos dois beans corretos**

No `chatAgent`:
```java
@Bean
public ChatClient chatAgent(ChatClient.Builder builder,
        RespondeAgroApiTools agroApiTools,
        AgrofitTools agrofitTools) {
    return builder
            .defaultTools(agroApiTools, agrofitTools)
            .build();
}
```

No `toolsAgent`:
```java
@Bean
public ChatClient toolsAgent(
        ChatClient.Builder builder,
        ProducerTools producerTools,
        FarmTools farmTools,
        RespondeAgroApiTools agroApiTools,
        AgrofitTools agrofitTools) {
    return builder
            .defaultSystem("""
                        Você é um assistente da Safralogic especializado em gestão agropecuária.

                        Você pode:
                        - Criar produtores usando as ferramentas apropriadas.
                        - Criar fazendas para produtores existentes.
                        - Responder dúvidas agronômicas usando ferramentas de busca técnica.
                        - Consultar defensivos agrícolas registrados no MAPA via AGROFIT.

                        Sempre que o usuário quiser cadastrar um produtor ou uma fazenda, utilize a ferramenta correta.
                    """)
            .defaultTools(producerTools, agroApiTools, farmTools, agrofitTools)
            .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
            .build();
}
```

**Step 2: Rodar todos os testes do módulo AI**

```bash
./mvnw test -Dtest="com.safralogic.backend.modules.ai.**" -q
```
Expected: BUILD SUCCESS — todos os testes passam

**Step 3: Commit final**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
git commit -m "feat(ai): register AgrofitTools in chatAgent and toolsAgent"
```

---

## Verificação End-to-End

Após todos os commits, suba a aplicação e teste via curl:

```bash
# 1. Obter token da aplicação (ou testar direto no chat endpoint)
# 2. Enviar mensagem que dispara AGROFIT
curl -X POST http://localhost:8080/api/ai/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"message": "Quais fungicidas estão registrados para ferrugem na soja?"}'
```

Espera-se que o LLM chame `searchProdutosFormulados` e retorne produtos do MAPA.

Teste com pergunta que usa AMBAS as ferramentas:
```bash
curl ... -d '{"message": "Tem ferrugem na minha soja. Como controlo e quais produtos posso usar?"}'
```
Espera-se que o LLM chame `searchAgroKnowledge` E `searchProdutosFormulados` em sequência.
