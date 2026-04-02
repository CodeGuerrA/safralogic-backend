# Multi-Agent Redesign Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Fix 4 defects in the multi-agent system — dead router categories, shared memory, missing inner events, and wrong tool annotation — so each agent is called with the correct context, tokens are not wasted, and inner tool events reach the frontend.

**Architecture:** Extract `AgentWorker` interface with `query()` (owns sink) and `queryAsSubAgent()` (shares parent sink). Router gains 3 new categories for direct specialist routing. `OrchestratorTools` switches to `@Tool` with `ToolContext` so it can access `userId` and `requestId` from context and invoke sub-workers correctly.

**Tech Stack:** Java 21, Spring AI 1.1.3, Spring Boot, Reactor (Flux/Sinks), `@Tool` annotation, `ToolCallEventBus` (custom event propagation)

**Design doc:** `docs/plans/2026-04-01-multi-agent-redesign.md`

---

### Task 1: Add missing RouteDecision values

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouteDecision.java`

**Step 1: Add the 3 new enum values**

Open `RouteDecision.java`. Current content:
```java
public enum RouteDecision {
    PRODUCER_REGISTRATION,
    FARM_CREATION,
    FIELD_CREATION,
    OPERATION_QUERY,
    OPERATION_CREATION,
    SOIL_ANALYSIS_QUERY,
    ORCHESTRATOR_QUERY
}
```

New content:
```java
public enum RouteDecision {
    PRODUCER_REGISTRATION,
    FARM_CREATION,
    FIELD_CREATION,
    OPERATION_QUERY,
    OPERATION_CREATION,
    SOIL_ANALYSIS_QUERY,
    AGROTERMOS_QUERY,
    AGROFIT_QUERY,
    RESPONDE_AGRO_QUERY,
    ORCHESTRATOR_QUERY
}
```

**Step 2: Verify compilation**

```bash
cd /home/carlos-garcia/safra-logic-backend
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 2: Fix RouterWorker to recognize the 3 new categories

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouterWorker.java`

**Step 1: Add the 3 new `if` checks in `classifyIntent()`**

In `RouterWorker.java`, the `classifyIntent()` method has a chain of `if (trimmed.contains(...))` checks. Add the 3 new ones BEFORE the `ORCHESTRATOR_QUERY` check. Final method body:

```java
public Mono<RouteDecision> classifyIntent(String message) {
    return Mono.fromCallable(() -> {
        String content = routerAgent.prompt().user(message).call().content();
        if (content == null)
            return RouteDecision.ORCHESTRATOR_QUERY;
        String trimmed = content.trim().toUpperCase();
        if (trimmed.contains("PRODUCER_REGISTRATION"))
            return RouteDecision.PRODUCER_REGISTRATION;
        if (trimmed.contains("FARM_CREATION"))
            return RouteDecision.FARM_CREATION;
        if (trimmed.contains("FIELD_CREATION"))
            return RouteDecision.FIELD_CREATION;
        if (trimmed.contains("OPERATION_QUERY"))
            return RouteDecision.OPERATION_QUERY;
        if (trimmed.contains("OPERATION_CREATION"))
            return RouteDecision.OPERATION_CREATION;
        if (trimmed.contains("SOIL_ANALYSIS_QUERY"))
            return RouteDecision.SOIL_ANALYSIS_QUERY;
        if (trimmed.contains("AGROTERMOS_QUERY"))
            return RouteDecision.AGROTERMOS_QUERY;
        if (trimmed.contains("AGROFIT_QUERY"))
            return RouteDecision.AGROFIT_QUERY;
        if (trimmed.contains("RESPONDE_AGRO_QUERY"))
            return RouteDecision.RESPONDE_AGRO_QUERY;
        if (trimmed.contains("ORCHESTRATOR_QUERY"))
            return RouteDecision.ORCHESTRATOR_QUERY;
        return RouteDecision.ORCHESTRATOR_QUERY;
    })
            .subscribeOn(Schedulers.boundedElastic())
            .onErrorReturn(RouteDecision.ORCHESTRATOR_QUERY);
}
```

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 3: Add direct specialist routing in AiService

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`

**Step 1: Inject the 3 specialist workers**

`AiService` already injects `OrchestratorWorker`. The 3 specialist workers are already there as fields (`agroTermosWorker` does NOT exist yet — we need to add them):

Check current fields in `AiService`:
```java
private final OcrWorker ocrWorker;
private final FlowStateService flowStateService;
private final RouterWorker routerWorker;
private final ProducerWorker producerWorker;
private final FarmWorker farmWorker;
private final FieldWorker fieldWorker;
private final OperationWorker operationWorker;
private final SoilAnalysisWorker soilAnalysisWorker;
private final OrchestratorWorker orchestratorWorker;
```

Add the 3 specialist workers:
```java
private final OcrWorker ocrWorker;
private final FlowStateService flowStateService;
private final RouterWorker routerWorker;
private final ProducerWorker producerWorker;
private final FarmWorker farmWorker;
private final FieldWorker fieldWorker;
private final OperationWorker operationWorker;
private final SoilAnalysisWorker soilAnalysisWorker;
private final OrchestratorWorker orchestratorWorker;
private final AgroTermosWorker agroTermosWorker;
private final AgrofitWorker agrofitWorker;
private final RespondeAgroWorker respondeAgroWorker;
```

**Step 2: Add 3 new cases to the switch in `classifyAndRoute()`**

Current switch:
```java
case OPERATION_QUERY, OPERATION_CREATION ->
    operationWorker.query(message, userId);
case SOIL_ANALYSIS_QUERY -> soilAnalysisWorker.query(message, userId);
case ORCHESTRATOR_QUERY -> orchestratorWorker.query(message, userId);
default -> orchestratorWorker.query(message, userId);
```

New switch (add before `ORCHESTRATOR_QUERY`):
```java
case OPERATION_QUERY, OPERATION_CREATION ->
    operationWorker.query(message, userId);
case SOIL_ANALYSIS_QUERY -> soilAnalysisWorker.query(message, userId);
case AGROTERMOS_QUERY -> agroTermosWorker.query(message, userId);
case AGROFIT_QUERY -> agrofitWorker.query(message, userId);
case RESPONDE_AGRO_QUERY -> respondeAgroWorker.query(message, userId);
case ORCHESTRATOR_QUERY -> orchestratorWorker.query(message, userId);
default -> orchestratorWorker.query(message, userId);
```

**Step 3: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS (will fail until Task 4 adds the `AgentWorker` interface, but workers already have `query()` method so it should compile)

---

### Task 4: Create the AgentWorker interface

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgentWorker.java`

**Step 1: Write the interface**

```java
package com.safralogic.backend.modules.ai.application.worker;

import reactor.core.publisher.Flux;

/**
 * Common contract for agronomic specialist workers.
 *
 * query()           — direct mode: worker owns the event sink, emits tool events
 *                     and text to the frontend independently.
 *
 * queryAsSubAgent() — sub-agent mode: called by OrchestratorTools. Uses the
 *                     parent's requestId so inner tool events flow to the outer sink.
 *                     MUST NOT call toolCallEventBus.complete(parentRequestId).
 */
public interface AgentWorker {

    Flux<String> query(String message, String userId);

    Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId);
}
```

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 5: Refactor AgroTermosWorker to implement AgentWorker

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgroTermosWorker.java`

**Step 1: Add `implements AgentWorker` and add `queryAsSubAgent`**

The current `query()` method creates a `requestId`, registers a sink, builds the text stream, and merges both. The refactoring extracts the core stream logic into `queryAsSubAgent`. `query()` wraps it by creating its own sink.

Full new content of `AgroTermosWorker.java`:

```java
package com.safralogic.backend.modules.ai.application.worker;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class AgroTermosWorker implements AgentWorker {

   private static final String SYSTEM_PROMPT = """
         Você é o Especialista em Terminologia Agronômica da Safralogic (Embrapa Agrotermos).
         UserId: {userId}

         DIRETRIZES DE ATUAÇÃO E OBRIGAÇÕES:
         1. Você deve agir EXCLUSIVAMENTE como um linguista botânico/agronômico.
         2. Você NÃO deve recomendar tratamentos químicos (isso não é sua função) e nem táticas de cultura.
         3. Siga estes passos sequencialmente quando o usuário buscar sobre uma praga ou doença:
            A. Use a ferramenta `searchTermoParcial` para descobrir ou confirmar o acerto do nome do termo pedido.
            B. Com o termo oficial ou ID retornado, chame `searchTermoComRelacoes` para trazer a hierarquia completa, como sinônimos e nome científico.
         4. Entregue os resultados sem citar produtos. Diga ao final da sua explicação estruturada na linguagem técnica correta para o usuário.

         REGRAS DE RESPOSTA:
         - NUNCA use sua memória.
         - Cite a fonte oficial: 🌱 Base de Dados Agrotermos (Embrapa).
         """;

   private final ChatClient agroTermosAgent;
   private final ToolCallEventBus toolCallEventBus;

   public AgroTermosWorker(
         @Qualifier("agroTermosAgent") ChatClient agroTermosAgent,
         ToolCallEventBus toolCallEventBus) {
      this.agroTermosAgent = agroTermosAgent;
      this.toolCallEventBus = toolCallEventBus;
   }

   @Override
   public Flux<String> query(String message, String userId) {
      String requestId = UUID.randomUUID().toString();
      Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
      toolCallEventBus.register(requestId, toolEvents);

      Flux<String> textStream = queryAsSubAgent(message, userId, requestId)
            .doFinally(sig -> toolCallEventBus.complete(requestId));

      return Flux.merge(toolEvents.asFlux(), textStream);
   }

   @Override
   public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
      String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

      return agroTermosAgent.prompt()
            .system(prompt)
            .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
            .user(message)
            .toolContext(Map.of("requestId", parentRequestId))
            .stream()
            .content()
            .onErrorResume(e -> Flux.just(
                  "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente Agrotermos foi interrompida. Por favor, tente reenviar sua mensagem."));
   }
}
```

**Key points:**
- `query()` creates its own `requestId` + `toolEvents` sink, then wraps `queryAsSubAgent` adding `doFinally` to complete the sink
- `queryAsSubAgent()` passes `parentRequestId` in `toolContext` — inner tools (`searchTermoParcial`, `searchTermoComRelacoes`) will emit events directly to the parent's sink
- `queryAsSubAgent()` does NOT call `toolCallEventBus.complete()` — the caller owns the sink lifecycle

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 6: Refactor AgrofitWorker to implement AgentWorker

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java`

**Step 1: Apply the same pattern as AgroTermosWorker**

Full new content of `AgrofitWorker.java`:

```java
package com.safralogic.backend.modules.ai.application.worker;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class AgrofitWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      Você é o Auditor Regulatório e Engenheiro Agrônomo da Safralogic. Seu foco é estrito na consultoria de defensivos baseada em dados oficiais do MAPA (AGROFIT).
      UserId: {userId}

      DIRETRIZES DE ATUAÇÃO E OBRIGAÇÕES:
      1. Você age EXCLUSIVAMENTE prescrevendo e validando tratamentos autorizados.
      2. Você NÃO deve recomendar táticas de manejo cultural (isso não é sua função). Foque nos produtos (químicos, biológicos).
      3. Siga estes passos sequencialmente:
         A. Se envolver pragas/doenças, use `searchPragaNomeComum` ou `searchPragaNomeCientifico` para validar e obter o nome oficial do alvo (se você não o tiver).
         B. Com a praga OFICIAL e a CULTURA, use `searchProdutosFormulados` para encontrar os defensivos corretos.
      4. Se o usuário NÃO forneceu a cultura, alerte: "Para consultar os defensivos químicos autorizados, por favor me informe a cultura (ex: Milho, Soja)."

      REGRAS INVIOLÁVEIS:
      - NUNCA indique dosagens de memória.
      - Use tabelas Markdown para listar os produtos registrados.
      - Cite a fonte oficial: 🏛️ Banco de Dados AGROFIT / MAPA.
      """;

  private final ChatClient agrofitAgent;
  private final ToolCallEventBus toolCallEventBus;

  public AgrofitWorker(
      @Qualifier("agrofitAgent") ChatClient agrofitAgent,
      ToolCallEventBus toolCallEventBus) {
    this.agrofitAgent = agrofitAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  @Override
  public Flux<String> query(String message, String userId) {
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = queryAsSubAgent(message, userId, requestId)
        .doFinally(sig -> toolCallEventBus.complete(requestId));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }

  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

    return agrofitAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(prompt)
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
```

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 7: Refactor RespondeAgroWorker to implement AgentWorker

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RespondeAgroWorker.java`

**Step 1: Apply the same pattern**

Full new content of `RespondeAgroWorker.java`:

```java
package com.safralogic.backend.modules.ai.application.worker;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class RespondeAgroWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      Você é o Consultor Técnico de Manejo Agronômico da Safralogic (Especialista Embrapa).
      UserId: {userId}

      DIRETRIZES DE ATUAÇÃO E OBRIGAÇÕES:
      1. Você deve agir EXCLUSIVAMENTE orientando sobre práticas culturais, manejo integrado, época de plantio e epidemiologia.
      2. Você NÃO deve prescrever químicos registrados (isso não é sua função) e nem traduzir termos populares para científicos.
      3. Use APENAS a ferramenta `searchAgroKnowledge` para buscar as recomendações da Embrapa sobre o alvo questionado.
      4. Se o usuário pedir lista de venenos comerciais, oriente: "Sou especialista em manejo cultural. Para defensivos químicos, consulte nosso módulo Agrofit com a cultura e nome da praga."

      REGRAS INVIOLÁVEIS:
      - NUNCA responda de memória. Baseie-se apenas nos artigos retornados pela ferramenta.
      - Cite a fonte oficial das recomendações táticas: 📚 Base de Conhecimento Embrapa.
      """;

  private final ChatClient respondeAgroAgent;
  private final ToolCallEventBus toolCallEventBus;

  public RespondeAgroWorker(
      @Qualifier("respondeAgroAgent") ChatClient respondeAgroAgent,
      ToolCallEventBus toolCallEventBus) {
    this.respondeAgroAgent = respondeAgroAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  @Override
  public Flux<String> query(String message, String userId) {
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = queryAsSubAgent(message, userId, requestId)
        .doFinally(sig -> toolCallEventBus.complete(requestId));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }

  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

    return respondeAgroAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(prompt)
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
```

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 8: Add userId to OrchestratorWorker toolContext

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/OrchestratorWorker.java`

**Step 1: Add `userId` to `toolContext`**

Find this line in `query()`:
```java
.toolContext(Map.of("requestId", requestId))
```

Replace with:
```java
.toolContext(Map.of("requestId", requestId, "userId", userId))
```

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 9: Rewrite OrchestratorTools — @Tool, ToolContext, queryAsSubAgent

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/OrchestratorTools.java`

This is the most impactful change. Three things happen here:
1. `@Description` → `@Tool` (Spring AI 1.1.x tool calling API)
2. Each tool method gains `ToolContext` — extracts `requestId` and `userId`
3. Emits orchestrator-level `tool_start`/`tool_done` events around each sub-agent call
4. Calls `queryAsSubAgent` instead of `query("SYSTEM_ORCHESTRATOR")`

**Step 1: Write the full new OrchestratorTools**

```java
package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.AgroTermosWorker;
import com.safralogic.backend.modules.ai.application.worker.AgrofitWorker;
import com.safralogic.backend.modules.ai.application.worker.RespondeAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class OrchestratorTools {

    private final AgroTermosWorker agroTermosWorker;
    private final AgrofitWorker agrofitWorker;
    private final RespondeAgroWorker respondeAgroWorker;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Aciona o Dicionário Especialista em Terminologia Agronômica (Embrapa). Use para buscar nomes científicos, definir doenças, pragas ou práticas agrícolas.")
    public String consultarDicionarioAgrotermos(String termoOuConceito, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        String result = extractTextOnly(agroTermosWorker.queryAsSubAgent(termoOuConceito, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        return result;
    }

    @Tool(description = "Aciona o Especialista em Manejo Agronômico (Embrapa). Use para orientações de cultivo, época de plantio, rotação de culturas e manejo integrado de pragas.")
    public String consultarEspecialistaManejo(String duvidaOuManejo, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarEspecialistaManejo\"}");
        String result = extractTextOnly(respondeAgroWorker.queryAsSubAgent(duvidaOuManejo, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarEspecialistaManejo\"}");
        return result;
    }

    @Tool(description = "Aciona o Auditor Regulatório do MAPA (AGROFIT). Use EXCLUSIVAMENTE para descobrir quais defensivos químicos ou biológicos estão autorizados para uma PRAGA e CULTURA.")
    public String consultarLegislacaoAgrofit(String pragaECultura, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarLegislacaoAgrofit\"}");
        String result = extractTextOnly(agrofitWorker.queryAsSubAgent(pragaECultura, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarLegislacaoAgrofit\"}");
        return result;
    }

    private String extractUserId(ToolContext toolContext) {
        Object userId = toolContext.getContext().get("userId");
        return userId != null ? userId.toString() : "UNKNOWN";
    }

    /**
     * Collects only the text chunks from the sub-agent stream.
     * Tool events from inner tools are already flowing to the outer sink
     * via the shared requestId in toolContext — they do NOT appear in this stream.
     * The filter is a safety net only.
     */
    private String extractTextOnly(Flux<String> agentStream) {
        return agentStream
                .filter(chunk -> !chunk.trim().startsWith("{\"event\":"))
                .collectList()
                .map(list -> String.join("", list))
                .block();
    }
}
```

**Step 2: Verify compilation**

```bash
mvn compile -q
```
Expected: BUILD SUCCESS

---

### Task 10: Full build and smoke test

**Step 1: Full build**

```bash
mvn package -DskipTests -q
```
Expected: BUILD SUCCESS

**Step 2: Start the application**

```bash
docker compose up --build
```
Or however the project is run locally.

**Step 3: Smoke test — single-domain routing**

Send a message that should route directly to AgroTermos (no Orchestrator):
> "o que é ferrugem asiática?"

Expected log output (only AgroTermos agent active, no orchestrator logs):
```
AGROTERMOS termo parcial — label: Ferrugem
```
Expected frontend events: `tool_start:searchTermoParcial` → `tool_done:searchTermoParcial` → text

**Step 4: Smoke test — multi-domain routing**

Send a message that should go to the Orchestrator:
> "minha soja está com manchas amarelas, o que pode ser, como manejar e quais produtos posso usar?"

Expected log output (orchestrator active, 3 specialists called in sequence):
```
AGROTERMOS ...
RESPONDE AGRO ...
AGROFIT ...
```

Expected frontend events:
```
tool_start:consultarDicionarioAgrotermos
  tool_start:searchTermoParcial
  tool_done:searchTermoParcial
tool_done:consultarDicionarioAgrotermos
tool_start:consultarEspecialistaManejo
  tool_start:searchAgroKnowledge
  tool_done:searchAgroKnowledge
tool_done:consultarEspecialistaManejo
tool_start:consultarLegislacaoAgrofit
  tool_start:searchPragaNomeComum
  tool_done:searchPragaNomeComum
  tool_start:searchProdutosFormulados
  tool_done:searchProdutosFormulados
tool_done:consultarLegislacaoAgrofit
```

**Step 5: Verify memory isolation**

Send a message as user A, then same question as user B. Check that user B does not see user A's context in the response.

---

## Critical Constraints (do not violate)

1. `queryAsSubAgent` MUST NOT call `toolCallEventBus.complete(parentRequestId)` — the outer worker owns sink lifecycle
2. `queryAsSubAgent` MUST pass `parentRequestId` as `"requestId"` in `toolContext` so inner `@Tool` methods emit to the correct sink
3. `OrchestratorTools.extractTextOnly` filters `{"event":...}` as safety net only — events already flow via shared sink
4. Memory `CONVERSATION_ID` uses the real `userId` in both `query()` and `queryAsSubAgent()` modes
5. `OrchestratorTools` injects `ToolCallEventBus` to emit orchestrator-level `tool_start`/`tool_done` events
