# RespondeAgro Tool Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Integrar a API RespondeAgro da Embrapa como `@Tool` no `chatAgent`, permitindo busca em conhecimento técnico-agrícola oficial sob demanda do LLM.

**Architecture:** `AgroApiClient` gerencia OAuth2 token com cache automático e faz chamadas HTTP à API. `AgroApiTools` expõe `@Tool searchAgroKnowledge(query)` que o LLM chama autonomamente. `chatAgent` recebe a tool via `.defaultTools(agroApiTools)`.

**Tech Stack:** Java 21, Spring Boot 3, Spring AI 1.1.3, `@ConfigurationProperties`, `RestClient` (Spring Boot 3.4), JUnit 5 + Mockito.

---

### Task 1: AgroApiProperties — configuração tipada

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AgroApiProperties.java`
- Modify: `src/main/resources/application.properties`

**Step 1: Criar o record de propriedades**

```java
package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agroapi")
public record AgroApiProperties(
        String tokenUrl,
        String baseUrl,
        String clientId,
        String clientSecret
) {}
```

**Step 2: Habilitar no `@SpringBootApplication` ou via `@EnableConfigurationProperties`**

Em `AiConfig.java`, adicionar no topo da classe:
```java
@EnableConfigurationProperties(AgroApiProperties.class)
```
E adicionar import: `org.springframework.boot.context.properties.EnableConfigurationProperties`

**Step 3: Adicionar propriedades no `application.properties`**

```properties
# AgroAPI — Embrapa RespondeAgro
agroapi.token-url=https://api.cnptia.embrapa.br/token
agroapi.base-url=https://api.cnptia.embrapa.br/respondeagro/v1
agroapi.client-id=${AGROAPI_CLIENT_ID:vCceCi_Ggyyo4LSO5YfaicqFsJQa}
agroapi.client-secret=${AGROAPI_CLIENT_SECRET:Y3mJvfv4aK99Rwfu9_NQ6a7fJRUa}
```

**Step 4: Compilar**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 5: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AgroApiProperties.java \
        src/main/resources/application.properties \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
git commit -m "feat(ai): add AgroApiProperties configuration for RespondeAgro API"
```

---

### Task 2: Records de domínio e deserialização

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/domain/dto/AgroApiResult.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiTokenResponse.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiSearchResponse.java`

**Step 1: Record de domínio puro (sem Spring)**

```java
package com.safralogic.backend.modules.ai.domain.dto;

public record AgroApiResult(
        String question,
        String answer,
        String book,
        String chapter,
        int year
) {}
```

**Step 2: Record de token OAuth2**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.agro;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AgroApiTokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("expires_in") long expiresIn
) {}
```

**Step 3: Record de resposta de busca (estrutura Elasticsearch)**

A resposta real tem formato:
```json
{"hits": {"hits": [{"_source": {"question":"...","answer":"...","book":"...","chapter":"...","year":2019}}]}}
```

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.agro;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgroApiSearchResponse(Hits hits) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hits(List<Hit> hits) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hit(@JsonProperty("_source") Source source) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Source(
            String question,
            String answer,
            String book,
            String chapter,
            int year
    ) {}
}
```

**Step 4: Compilar**
```bash
./mvnw compile -q
```

**Step 5: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/domain/dto/AgroApiResult.java \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/
git commit -m "feat(ai): add AgroApiResult domain record and HTTP response DTOs"
```

---

### Task 3: AgroApiClient — HTTP client com token cache

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiClient.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiClientTest.java`

**Step 1: Escrever o teste que falha**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.agro;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;

@ExtendWith(MockitoExtension.class)
class AgroApiClientTest {

    @Mock private RestClient restClient;
    @Mock private RestClient.RequestBodyUriSpec uriSpec;
    @Mock private RestClient.RequestBodySpec bodySpec;
    @Mock private RestClient.ResponseSpec responseSpec;

    private AgroApiClient client;

    @BeforeEach
    void setUp() {
        AgroApiProperties props = new AgroApiProperties(
                "https://api.cnptia.embrapa.br/token",
                "https://api.cnptia.embrapa.br/respondeagro/v1",
                "client-id",
                "client-secret"
        );
        client = new AgroApiClient(props, restClient);
        // Injetar token válido para evitar chamada real
        client.injectTokenForTest("test-token", System.currentTimeMillis() + 3600_000L);
    }

    @Test
    @DisplayName("Deve retornar lista de AgroApiResult para query válida")
    void should_return_results_for_valid_query() {
        var source = new AgroApiSearchResponse.Source("Q?", "<p>A.</p>", "Soja", "Doenças", 2019);
        var hit = new AgroApiSearchResponse.Hit(source);
        var hits = new AgroApiSearchResponse.Hits(List.of(hit));
        var response = new AgroApiSearchResponse(hits);

        when(restClient.post()).thenReturn(uriSpec);
        when(uriSpec.uri(anyString())).thenReturn(bodySpec);
        when(bodySpec.header(anyString(), anyString())).thenReturn(bodySpec);
        when(bodySpec.contentType(any())).thenReturn(bodySpec);
        when(bodySpec.body(any())).thenReturn(bodySpec);
        when(bodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(AgroApiSearchResponse.class)).thenReturn(response);

        List<AgroApiResult> results = client.search("ferrugem soja", 3);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).question()).isEqualTo("Q?");
        assertThat(results.get(0).answer()).isEqualTo("A.");
        assertThat(results.get(0).book()).isEqualTo("Soja");
    }

    @Test
    @DisplayName("Deve retornar lista vazia quando API não retorna hits")
    void should_return_empty_list_when_no_hits() {
        var response = new AgroApiSearchResponse(new AgroApiSearchResponse.Hits(List.of()));

        when(restClient.post()).thenReturn(uriSpec);
        when(uriSpec.uri(anyString())).thenReturn(bodySpec);
        when(bodySpec.header(anyString(), anyString())).thenReturn(bodySpec);
        when(bodySpec.contentType(any())).thenReturn(bodySpec);
        when(bodySpec.body(any())).thenReturn(bodySpec);
        when(bodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(AgroApiSearchResponse.class)).thenReturn(response);

        List<AgroApiResult> results = client.search("xyz", 3);

        assertThat(results).isEmpty();
    }
}
```

**Step 2: Rodar e confirmar que falha (classe não existe ainda)**
```bash
./mvnw test -pl . -Dtest=AgroApiClientTest -q 2>&1 | tail -5
```
Expected: FAIL — compilation error

**Step 3: Implementar AgroApiClient**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.agro;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class AgroApiClient {

    private static final int TOKEN_EXPIRY_MARGIN_SECONDS = 60;

    private final AgroApiProperties props;
    private final RestClient restClient;

    private String cachedToken;
    private long tokenExpiresAt;

    public AgroApiClient(AgroApiProperties props, RestClient.Builder restClientBuilder) {
        this.props = props;
        this.restClient = restClientBuilder.build();
    }

    // Constructor for tests
    AgroApiClient(AgroApiProperties props, RestClient restClient) {
        this.props = props;
        this.restClient = restClient;
    }

    // Test helper to inject token
    void injectTokenForTest(String token, long expiresAt) {
        this.cachedToken = token;
        this.tokenExpiresAt = expiresAt;
    }

    public List<AgroApiResult> search(String query, int size) {
        String token = getValidToken();
        String url = props.baseUrl() + "/_search/template";

        var body = Map.of(
                "id", "query_all",
                "params", Map.of("query_string", query, "size", size, "from", 0)
        );

        try {
            AgroApiSearchResponse response = restClient.post()
                    .uri(url)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(AgroApiSearchResponse.class);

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
                        return new AgroApiResult(s.question(), cleanAnswer, s.book(), s.chapter(), s.year());
                    })
                    .toList();
        } catch (Exception e) {
            log.error("AgroAPI search failed for query '{}': {}", query, e.getMessage());
            throw new AiIntegrationException("Falha ao buscar na base RespondeAgro: " + e.getMessage(), e);
        }
    }

    private String getValidToken() {
        long nowSeconds = Instant.now().getEpochSecond();
        if (cachedToken != null && tokenExpiresAt > nowSeconds + TOKEN_EXPIRY_MARGIN_SECONDS) {
            return cachedToken;
        }
        return fetchNewToken();
    }

    private String fetchNewToken() {
        String credentials = Base64.getEncoder().encodeToString(
                (props.clientId() + ":" + props.clientSecret()).getBytes());

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");

        try {
            AgroApiTokenResponse token = restClient.post()
                    .uri(props.tokenUrl())
                    .header("Authorization", "Basic " + credentials)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(AgroApiTokenResponse.class);

            if (token == null || token.accessToken() == null) {
                throw new AiIntegrationException("Token OAuth2 da AgroAPI retornou vazio");
            }

            this.cachedToken = token.accessToken();
            this.tokenExpiresAt = Instant.now().getEpochSecond() + token.expiresIn();
            log.debug("AgroAPI token renovado, expira em {}s", token.expiresIn());
            return this.cachedToken;
        } catch (AiIntegrationException e) {
            throw e;
        } catch (Exception e) {
            throw new AiIntegrationException("Falha ao obter token OAuth2 da AgroAPI: " + e.getMessage(), e);
        }
    }
}
```

**Step 4: Rodar testes**
```bash
./mvnw test -pl . -Dtest=AgroApiClientTest -q 2>&1 | tail -10
```
Expected: BUILD SUCCESS, 2 tests passed

**Step 5: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/ \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/
git commit -m "feat(ai): add AgroApiClient with OAuth2 token cache for RespondeAgro"
```

---

### Task 4: AgroApiTools — @Tool para o LLM

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiTools.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiToolsTest.java`

**Step 1: Escrever teste que falha**

```java
package com.safralogic.backend.modules.ai.infrastructure.tools;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.adapter.agro.AgroApiClient;

@ExtendWith(MockitoExtension.class)
class AgroApiToolsTest {

    @Mock private AgroApiClient agroApiClient;
    @InjectMocks private AgroApiTools agroApiTools;

    @Test
    @DisplayName("Deve formatar resultados da API em texto estruturado")
    void should_format_results_as_structured_text() {
        when(agroApiClient.search("ferrugem soja", 4)).thenReturn(List.of(
                new AgroApiResult("Como controlar ferrugem?", "Use fungicida.", "Soja", "Doenças", 2019)
        ));

        String result = agroApiTools.searchAgroKnowledge("ferrugem soja");

        assertThat(result).contains("Found 1 result");
        assertThat(result).contains("Book: Soja");
        assertThat(result).contains("Q: Como controlar ferrugem?");
        assertThat(result).contains("A: Use fungicida.");
    }

    @Test
    @DisplayName("Deve retornar mensagem quando nenhum resultado é encontrado")
    void should_return_no_results_message_when_empty() {
        when(agroApiClient.search("xyz123", 4)).thenReturn(List.of());

        String result = agroApiTools.searchAgroKnowledge("xyz123");

        assertThat(result).contains("No results found");
    }
}
```

**Step 2: Rodar e confirmar que falha**
```bash
./mvnw test -pl . -Dtest=AgroApiToolsTest -q 2>&1 | tail -5
```
Expected: FAIL

**Step 3: Implementar AgroApiTools**

```java
package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.adapter.agro.AgroApiClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgroApiTools {

    private static final int MAX_RESULTS = 4;

    private final AgroApiClient agroApiClient;

    @Tool(description = "Search Embrapa's RespondeAgro knowledge base for technical agricultural Q&A. "
            + "Use for questions about crops, soil management, pests, diseases, fertilization, irrigation, "
            + "livestock, and any farming practices. Returns official answers from Embrapa researchers. "
            + "Always use this tool before answering agricultural technical questions.")
    public String searchAgroKnowledge(String query) {
        log.debug("AgroAPI search: '{}'", query);
        List<AgroApiResult> results = agroApiClient.search(query, MAX_RESULTS);

        if (results.isEmpty()) {
            return "No results found in Embrapa's RespondeAgro knowledge base for: " + query;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Found ").append(results.size()).append(" result")
          .append(results.size() > 1 ? "s" : "")
          .append(" from Embrapa's RespondeAgro knowledge base:\n\n");

        for (int i = 0; i < results.size(); i++) {
            AgroApiResult r = results.get(i);
            sb.append("[").append(i + 1).append("] ");
            sb.append("Book: ").append(r.book());
            if (r.chapter() != null) sb.append(" | Chapter: ").append(r.chapter());
            sb.append(" (").append(r.year()).append(")\n");
            sb.append("Q: ").append(r.question()).append("\n");
            sb.append("A: ").append(r.answer()).append("\n\n");
        }

        return sb.toString().trim();
    }
}
```

**Step 4: Rodar testes**
```bash
./mvnw test -pl . -Dtest=AgroApiToolsTest -q 2>&1 | tail -10
```
Expected: BUILD SUCCESS, 2 tests passed

**Step 5: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiTools.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiToolsTest.java
git commit -m "feat(ai): add AgroApiTools @Tool for LLM-driven RespondeAgro search"
```

---

### Task 5: Conectar tool ao chatAgent

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`

**Step 1: Adicionar `AgroApiTools` ao `chatAgent` bean**

No método `chatAgent`, adicionar parâmetro e `.defaultTools()`:

```java
@Bean
public ChatClient chatAgent(ChatClient.Builder builder, AgroApiTools agroApiTools) {
    return builder
            .defaultSystem("Você é um assistente da Safralogic especializado em dados agrícolas.")
            .defaultTools(agroApiTools)
            .build();
}
```

**Step 2: Compilar**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 3: Rodar todos os testes do módulo ai**
```bash
./mvnw test -pl . -Dtest="com.safralogic.backend.modules.ai.**" -q 2>&1 | tail -15
```
Expected: todos passam.

NOTA: `AiServiceTest` constrói `AiService` diretamente — como `AiService` agora tem `routerAgent` no construtor, o teste precisa ser atualizado para passar o mock do `routerAgent`. Se falhar, adicionar `@Mock private ChatClient routerAgent;` e atualizar o `setUp()`:
```java
aiService = new AiService(ocrWorker, producerCreationWorker, chatAgent, routerAgent);
```

**Step 4: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java \
        src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java
git commit -m "feat(ai): connect AgroApiTools to chatAgent as default tool"
```

---

### Task 6: Verificação final

**Step 1: Rodar todos os testes**
```bash
./mvnw test -q 2>&1 | tail -20
```
Expected: BUILD SUCCESS

**Step 2: Build completo**
```bash
./mvnw package -DskipTests -q
```
Expected: BUILD SUCCESS

**Step 3: Commit final se houver arquivos pendentes**
```bash
git status
```
