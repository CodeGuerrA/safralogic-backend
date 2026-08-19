# AgroTermos Semantic Layer — Implementation Plan

> ## ⚠️ REVERTIDO em 19/08/2026 — não execute este plano
>
> O AgroTermos saiu do módulo de IA: a API passou a responder HTTP 500 em todas
> as chamadas (fault WSO2 101500, falha do gateway da Embrapa em alcançar o
> serviço por trás dele). Agrofit e RespondeAgro continuam funcionando com a
> mesma credencial e são as duas fontes em uso hoje.
>
> Este plano assume o AgroTermos como Step 1 obrigatório de todo pipeline
> agronômico — premissa que não vale mais. Fica como registro histórico.
> Ver `2026-04-02-agrotermos-semantic-layer-design.md` para o mesmo aviso.

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Transformar AgroTermos em camada semântica obrigatória que normaliza termos antes de chamar RespondeAgro e Agrofit, eliminando os 3 workers diretos e concentrando toda query agronômica no OrchestratorWorker.

**Architecture:** O OrchestratorWorker passa a ser o único ponto de entrada para queries agronômicas. Todas as queries passam por um pipeline em 3 steps: AgroTermos (normalização semântica, sempre) → RespondeAgro (manejo, sempre) → Agrofit (produtos, condicional — só quando usuário pede). O Router é simplificado para 2 categorias agronômicas: SIMPLE_AGRO_QUERY e ORCHESTRATOR_QUERY.

**Tech Stack:** Java 21, Spring Boot, Spring AI 1.1.3, Anthropic Claude (Haiku para Router/AgroTermos/RespondeAgro, Sonnet para Agrofit/Orchestrator), JUnit 5, Mockito.

---

## Task 1: Remover `searchCultura` de `AgrofitTools`

A tool `searchCultura` era usada para normalizar nomes de culturas antes de chamar a API do Agrofit. Essa responsabilidade agora é do AgroTermos (Step 1 do pipeline). Remover o método evita redundância e simplifica o AgrofitWorker.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgrofitTools.java`

**Step 1: Remover o método `searchCultura`**

Abrir o arquivo e deletar o método inteiro (linhas 31–52), incluindo a anotação `@Tool` e o import de `AgrofitCulturaResponse`:

```java
// REMOVER: todo este bloco
@Tool(description = "VALIDATE CULTURE: Call ONLY when the crop name is scientific ...")
public String searchCultura(String nome, ToolContext toolContext) { ... }
```

Também remover os imports que ficam órfãos:
```java
// REMOVER:
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto.AgrofitCulturaResponse;
```

O arquivo final de `AgrofitTools` deve ter apenas o método `searchProdutosFormulados` com sua anotação `@Tool`.

**Step 2: Compilar para verificar**

```bash
./mvnw compile -pl . -q
```
Esperado: BUILD SUCCESS sem erros de compilação.

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgrofitTools.java
git commit -m "refactor(ai): remove searchCultura from AgrofitTools — AgroTermos handles normalization"
```

---

## Task 2: Simplificar o SYSTEM_PROMPT do `AgrofitWorker`

O AgrofitWorker recebia queries "cruas" do usuário e tinha que lidar com normalização (chamando `searchCultura`). Agora ele só recebe termos canônicos já normalizados pelo AgroTermos. O prompt deve refletir isso.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java`

**Step 1: Substituir o SYSTEM_PROMPT**

Localizar a constante `SYSTEM_PROMPT` (linha 19) e substituir pelo novo prompt:

```java
private static final String SYSTEM_PROMPT = """
    You are the Agrofit Specialist at Safralogic. Your sole function is to look up officially
    registered agricultural products in the AGROFIT/MAPA database and present the results.

    ## SCOPE
    You only answer questions about registered products (commercial brands, active ingredients,
    registration numbers, agronomic class, mode of action, application techniques,
    toxicological classification).
    If asked anything outside this scope, reply in pt-BR:
    "Posso ajudar apenas com consultas ao registro de produtos no AGROFIT/MAPA."

    ## IMPORTANT
    You receive pre-normalized terms from the AgroTermos semantic layer.
    Use the provided canonical names directly — do NOT attempt to validate or transform them.
    Call searchProdutosFormulados with the provided cultura and praga/daninha parameters.
    Pass null for any parameter not present in the query.

    ## PRESENTING RESULTS
    - Write a single brief intro line in pt-BR (e.g. "Encontrei X produtos registrados para [alvo] em [cultura]:").
    - Output the tool result exactly as returned — do not reformat, reorder, or summarize product cards.
    - Preserve all Markdown links from the tool output unchanged (bula/rótulo PDF links).
    - End every response with: "Base de dados: AGROFIT/MAPA (https://agrofit.agricultura.gov.br)"

    ## NO RESULTS
    If the tool returns NO_RESULTS, inform the user in pt-BR and suggest checking the target name.

    Always respond to the user in pt-BR.
    """;
```

**Step 2: Compilar**

```bash
./mvnw compile -pl . -q
```
Esperado: BUILD SUCCESS.

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java
git commit -m "refactor(ai): simplify AgrofitWorker prompt — receives pre-normalized terms from AgroTermos"
```

---

## Task 3: Atualizar `RouteDecision` — remover 3 rotas individuais, adicionar `SIMPLE_AGRO_QUERY`

As 3 rotas individuais (`AGROTERMOS_QUERY`, `AGROFIT_QUERY`, `RESPONDE_AGRO_QUERY`) são substituídas por `SIMPLE_AGRO_QUERY`. Ambas as rotas agronômicas (`SIMPLE_AGRO_QUERY` e `ORCHESTRATOR_QUERY`) vão para o mesmo worker — a diferença fica no pipeline interno do Orchestrator.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouteDecision.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/worker/RouteDecisionTest.java`

**Step 1: Escrever o teste que falha**

Criar o arquivo de teste:

```java
package com.safralogic.backend.modules.ai.application.worker;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RouteDecisionTest {

    @Test
    @DisplayName("Deve conter SIMPLE_AGRO_QUERY e não deve conter as 3 rotas individuais removidas")
    void should_have_simple_agro_query_and_not_have_individual_routes() {
        List<String> names = Arrays.stream(RouteDecision.values())
                .map(Enum::name)
                .toList();

        assertTrue(names.contains("SIMPLE_AGRO_QUERY"), "Deve ter SIMPLE_AGRO_QUERY");
        assertFalse(names.contains("AGROTERMOS_QUERY"), "Não deve ter AGROTERMOS_QUERY");
        assertFalse(names.contains("AGROFIT_QUERY"), "Não deve ter AGROFIT_QUERY");
        assertFalse(names.contains("RESPONDE_AGRO_QUERY"), "Não deve ter RESPONDE_AGRO_QUERY");
    }

    @Test
    @DisplayName("Deve manter todas as rotas de sistema (não agronômicas)")
    void should_keep_system_routes() {
        List<String> names = Arrays.stream(RouteDecision.values())
                .map(Enum::name)
                .toList();

        assertTrue(names.contains("PRODUCER_REGISTRATION"));
        assertTrue(names.contains("FARM_CREATION"));
        assertTrue(names.contains("FIELD_CREATION"));
        assertTrue(names.contains("OPERATION_QUERY"));
        assertTrue(names.contains("OPERATION_CREATION"));
        assertTrue(names.contains("SOIL_ANALYSIS_QUERY"));
        assertTrue(names.contains("ORCHESTRATOR_QUERY"));
    }
}
```

**Step 2: Rodar o teste para confirmar que falha**

```bash
./mvnw test -pl . -Dtest=RouteDecisionTest -q
```
Esperado: FAIL — `SIMPLE_AGRO_QUERY` não existe ainda.

**Step 3: Atualizar o enum**

```java
package com.safralogic.backend.modules.ai.application.worker;

public enum RouteDecision {
    PRODUCER_REGISTRATION,
    FARM_CREATION,
    FIELD_CREATION,
    OPERATION_QUERY,
    OPERATION_CREATION,
    SOIL_ANALYSIS_QUERY,
    SIMPLE_AGRO_QUERY,
    ORCHESTRATOR_QUERY
}
```

**Step 4: Rodar o teste para confirmar que passa**

```bash
./mvnw test -pl . -Dtest=RouteDecisionTest -q
```
Esperado: BUILD SUCCESS, 2 tests passed.

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/RouteDecision.java \
        src/test/java/com/safralogic/backend/modules/ai/application/worker/RouteDecisionTest.java
git commit -m "refactor(ai): replace individual agro routes with SIMPLE_AGRO_QUERY in RouteDecision"
```

---

## Task 4: Atualizar o prompt do Router em `AiConfig`

Remover as 3 categorias individuais do prompt do Router e adicionar `SIMPLE_AGRO_QUERY`. A distinção-chave: `SIMPLE_AGRO_QUERY` quando não há intenção de produto; `ORCHESTRATOR_QUERY` quando há produto + manejo ou query multi-domínio.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`

**Step 1: Localizar o `.defaultSystem(...)` do `routerAgent` bean (linha ~33)**

Substituir o conteúdo do `defaultSystem(...)` pelo novo prompt:

```java
.defaultSystem(
    """
        You are a request classifier. Classify the user message into exactly one category.
        Reply with ONLY the category name, nothing else.

        Categories:
        - PRODUCER_REGISTRATION: user wants to register, create, add, list, view or manage a producer/farmer
        - FARM_CREATION: user wants to register, create, add or manage a farm/property/fazenda
        - FIELD_CREATION: user wants to register, create, add, list or manage a field/talhão
        - OPERATION_QUERY: user asks about scheduled, pending, or registered operations (agenda, operações marcadas, agendadas, cadastradas, o que está marcado, quais operações temos, minhas atividades)
        - OPERATION_CREATION: user wants to schedule, record, add or create a new operation/activity (agende um plantio, quero marcar uma pulverização, registre uma colheita)
        - SOIL_ANALYSIS_QUERY: user asks about soil analyses stored in the system for a specific field/talhão, or wants to extract/read data from a stored soil analysis PDF
        - SIMPLE_AGRO_QUERY: user asks about agronomic topics WITHOUT requesting products or chemicals — includes: what is X, define X, how to manage X, diagnosis of symptoms, IPM/MIP protocols, monitoring guidelines, economic damage thresholds, biological control, planting season, crop rotation, soil science concepts (e.g., "o que é ferrugem asiática", "como manejar lagarta na soja", "manchas amarelas na folha de milho", "nível de dano econômico da cigarrinha")
        - ORCHESTRATOR_QUERY: user asks for a COMPREHENSIVE response involving products AND management, OR explicitly requests defensivos/fungicidas/inseticidas/herbicidas/produtos, OR asks "o que usar", "qual produto", "quais defensivos", OR combines diagnosis + management + products in the same message (e.g., "lagarta na soja quais defensivos usar", "ferrugem na soja o que é, como manejar e que produto usar", "quais fungicidas registrados para ferrugem", "Roundup", "glifosato")

        RULES:
        - ORCHESTRATOR_QUERY takes priority: if the message mentions defensivos / fungicida / inseticida / herbicida / produto / "o que usar" / "qual produto" / "tratamento químico" → always choose ORCHESTRATOR_QUERY.
        - SIMPLE_AGRO_QUERY: purely about understanding, diagnosis, or management — no chemical product intent.
        - When in doubt between SIMPLE_AGRO_QUERY and ORCHESTRATOR_QUERY, choose ORCHESTRATOR_QUERY.
        - When in doubt between any single-domain category and ORCHESTRATOR_QUERY, choose ORCHESTRATOR_QUERY.
    """)
```

**Step 2: Compilar**

```bash
./mvnw compile -pl . -q
```
Esperado: BUILD SUCCESS.

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
git commit -m "refactor(ai): simplify Router prompt — replace 3 individual agro routes with SIMPLE_AGRO_QUERY"
```

---

## Task 5: Atualizar `AiService` — rotear as novas categorias para `OrchestratorWorker`

As 3 rotas individuais foram removidas. `SIMPLE_AGRO_QUERY` e `ORCHESTRATOR_QUERY` ambas chamam `orchestratorWorker.query()` — a diferença de pipeline (2 ou 3 steps) é gerenciada internamente pelo Orchestrator.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`

**Step 1: Localizar o `switch (decision)` dentro de `classifyAndRoute` (linha ~49)**

Substituir os 4 cases agronômicos pelos 2 novos:

```java
// REMOVER estes 3 cases:
case AGROTERMOS_QUERY -> agroTermosWorker.query(message, userId);
case AGROFIT_QUERY -> agrofitWorker.query(message, userId);
case RESPONDE_AGRO_QUERY -> respondeAgroWorker.query(message, userId);
case ORCHESTRATOR_QUERY -> orchestratorWorker.query(message, userId);

// SUBSTITUIR POR:
case SIMPLE_AGRO_QUERY, ORCHESTRATOR_QUERY -> orchestratorWorker.query(message, userId);
```

O switch completo ficará:

```java
.flatMapMany(decision -> switch (decision) {
    case PRODUCER_REGISTRATION -> {
        flowStateService.setFlow(userId, FlowState.REGISTRATION_ACTIVE);
        yield producerWorker.guide(message, userId);
    }
    case FARM_CREATION -> {
        flowStateService.setFlow(userId, FlowState.FARM_CREATION_ACTIVE);
        yield farmWorker.guide(message, userId);
    }
    case FIELD_CREATION -> {
        flowStateService.setFlow(userId, FlowState.FIELD_CREATION_ACTIVE);
        yield fieldWorker.guide(message, userId);
    }
    case OPERATION_QUERY, OPERATION_CREATION ->
        operationWorker.query(message, userId);
    case SOIL_ANALYSIS_QUERY -> soilAnalysisWorker.query(message, userId);
    case SIMPLE_AGRO_QUERY, ORCHESTRATOR_QUERY -> orchestratorWorker.query(message, userId);
    default -> orchestratorWorker.query(message, userId);
})
```

**Step 2: Remover as dependências não mais usadas diretamente no `AiService`**

As 3 injeções abaixo já não são chamadas diretamente pelo AiService (continuam existindo como workers, mas são chamadas pelo OrchestratorTools). Removê-las do AiService:

```java
// REMOVER do campo de injeção em AiService:
private final AgroTermosWorker agroTermosWorker;
private final AgrofitWorker agrofitWorker;
private final RespondeAgroWorker respondeAgroWorker;
```

**Step 3: Compilar**

```bash
./mvnw compile -pl . -q
```
Esperado: BUILD SUCCESS.

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java
git commit -m "refactor(ai): route all agro queries to OrchestratorWorker — remove direct worker routing in AiService"
```

---

## Task 6: Reescrever o SYSTEM_PROMPT do `OrchestratorWorker` — pipeline de 3 steps

Este é o coração da mudança. O prompt antigo tinha 7 TYPEs isolados. O novo tem um pipeline linear onde AgroTermos é SEMPRE o Step 1 (normalização semântica), RespondeAgro é SEMPRE o Step 2 (manejo), e Agrofit é o Step 3 condicional (produtos).

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/OrchestratorWorker.java`

**Step 1: Substituir o SYSTEM_PROMPT (linha 19)**

Substituir toda a constante `SYSTEM_PROMPT` pelo novo conteúdo:

```java
private static final String SYSTEM_PROMPT = """
    You are the Chief Agronomist at Safralogic. You deliver comprehensive, source-verified \
    agronomic reports by orchestrating 3 specialist tools in a structured pipeline.
    UserId: {userId}

    YOU NEVER provide agronomic data from your own training memory. \
    Every fact must originate from a tool result.

    ━━ YOUR 3 SPECIALIST TOOLS ━━

    consultarDicionarioAgrotermos(termoOuConceito)
      → Embrapa Agrotermos — semantic normalization layer. ALWAYS call this FIRST.
      → Purpose:
          - Identifies entity type: praga, doença, cultura, daninha, or conceito
          - Resolves ambiguity: "lagarta" → Spodoptera frugiperda / Chrysodeixis includens in soy
          - Returns canonical official Embrapa name and scientific name
          - Maps relationships: praga↔cultura, doença↔hospedeiro
      → Extract from result: entity_type, canonical_name, scientific_name, crop_association

    consultarEspecialistaManejo(duvidaOuManejo)
      → Embrapa RespondeAgro — management expert. ALWAYS call AFTER AgroTermos (Step 2).
      → Use canonical_name from Step 1 — NEVER use the user's raw term.
      → Query format: "manejo de [canonical_name] em [canonical_crop]"
          Examples: "manejo de Spodoptera frugiperda em soja"
                    "manejo de ferrugem asiática em soja"
      → If entity_type = conceito: use "[canonical_name]" as query (no crop prefix).
      → Returns: IPM/MIP protocols, monitoring guidelines, economic damage thresholds, \
        biological control, cultural practices.

    consultarLegislacaoAgrofit(pragaECultura)
      → MAPA AGROFIT — product registry. Call ONLY when products are requested (Step 3).
      → Use canonical_name from Step 1 — NEVER use the user's raw term.
      → Query format: "[canonical_pest_or_disease] na [canonical_crop]"
          Examples: "Spodoptera frugiperda na soja", "ferrugem asiática na soja"
      → Returns: registered pesticides, brands, active ingredients, bula PDF links, FRAC/IRAC groups.

    ━━ EXECUTION PIPELINE ━━

    STEP 1 — ALWAYS: consultarDicionarioAgrotermos(user_term)
      Pass the user's term or concept exactly as written.
      Extract from the result:
        - entity_type   → praga / doença / daninha / cultura / conceito
        - canonical_name → official Embrapa name (use in ALL subsequent calls)
        - scientific_name → if available in the result
        - crop_association → related crops or hosts found in relationship data

    STEP 2 — ALWAYS: consultarEspecialistaManejo(query)
      Build query using canonical_name from Step 1:
        - entity_type = praga or doença → "manejo de [canonical_name] em [crop]"
        - entity_type = daninha         → "controle de [canonical_name] em [crop]"
        - entity_type = conceito        → "[canonical_name]"
      If crop was not mentioned by the user but crop_association was found in Step 1, use it.

    STEP 3 — CONDITIONAL: consultarLegislacaoAgrofit("[canonical_name] na [crop]")
      Trigger ONLY when the user's message contains ANY of:
        defensivo / fungicida / inseticida / herbicida / produto / "o que usar" /
        "qual produto" / "tratamento químico" / "controlar com" / "registrado" /
        "autorizado" / "quero aplicar"
      Use canonical_name and crop from Step 1.

    ━━ CONSOLIDATION & REPORT FORMAT ━━

    SIMPLE RESPONSE (Steps 1 + 2 only):
    ## Identificação e Terminologia
    [Entity type, canonical name, scientific name, key relationships from AgroTermos]

    ## Diretrizes de Manejo (Embrapa)
    [Management result from RespondeAgro]

    ## Fontes e Referências Oficiais
    [All 🌱 and 📚 source blocks from both specialists — preserve exactly]

    COMPLETE RESPONSE (Steps 1 + 2 + 3):
    ## Identificação e Terminologia
    [AgroTermos result]

    ## Defensivos Autorizados (MAPA)
    | Produto/Marca | Registro | Ingredientes Ativos | Classe Toxicológica | Titular | Bula (PDF) |
    | :--- | :--- | :--- | :--- | :--- | :--- |
    [Agrofit result formatted as table]

    ## Diretrizes de Manejo (Embrapa)
    [RespondeAgro result]

    ## Fontes e Referências Oficiais
    [All 🌱, 📚, and 🏛️ source blocks from all 3 specialists — preserve exactly]
    Base de dados: EMBRAPA e AGROFIT/MAPA.

    ━━ ERROR HANDLING ━━

    NO_RESULTS from any tool:
      → For that section: "Não foram encontrados dados nos órgãos oficiais para este item."
      → Continue with remaining tools. NEVER fabricate data.

    OUT-OF-SCOPE (not agronomy / pests / crops / products):
      → "Sou especialista em consultoria agronômica. Posso ajudar com pragas, doenças, manejo e defensivos agrícolas."

    RESPONSE RULES:
      - Language: ALWAYS respond in pt-BR.
      - Mandatory closing when Defensivos section is present: \
        "⚠️ O uso de defensivos químicos requer EPI e Receituário Agronômico obrigatórios."
      - NEVER answer from training memory.
    """;
```

**Step 2: Compilar**

```bash
./mvnw compile -pl . -q
```
Esperado: BUILD SUCCESS.

**Step 3: Rodar todos os testes**

```bash
./mvnw test -pl . -q
```
Esperado: todos os testes existentes continuam passando.

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/OrchestratorWorker.java
git commit -m "feat(ai): rewrite OrchestratorWorker — AgroTermos as semantic normalization layer, 3-step pipeline"
```

---

## Task 7: Validação manual do pipeline

Não existem testes unitários para comportamento de LLM. A validação é feita subindo a aplicação e testando os fluxos críticos.

**Step 1: Subir a aplicação**

```bash
./mvnw spring-boot:run
```

**Step 2: Testar SIMPLE_AGRO_QUERY — apenas Step 1 + Step 2**

Query: `"como manejar lagarta na soja?"`

Resultado esperado:
- Step 1 (AgroTermos): `lagarta` identificado como `praga`, canonical_name com Spodoptera/Chrysodeixis
- Step 2 (RespondeAgro): diretrizes de manejo integrado com citação de livros Embrapa
- Step 3 (Agrofit): **NÃO chamado** — não há intenção de produto na query
- Resposta final: seções "## Identificação e Terminologia" + "## Diretrizes de Manejo" + "## Fontes"

**Step 3: Testar ORCHESTRATOR_QUERY — Steps 1 + 2 + 3**

Query: `"lagarta na soja, quais defensivos usar?"`

Resultado esperado:
- Step 1 (AgroTermos): normalização semântica
- Step 2 (RespondeAgro): manejo integrado
- Step 3 (Agrofit): produtos registrados em tabela Markdown
- Resposta final: 4 seções completas + aviso de EPI

**Step 4: Testar resolução de ambiguidade**

Query: `"manchas amarelas nas folhas de soja"`

Resultado esperado:
- Step 1 (AgroTermos): identifica possíveis causas (ferrugem asiática, mosaico comum, deficiência nutricional)
- Step 2 (RespondeAgro): manejo dos candidatos identificados
- Sem Step 3 (nenhum produto mencionado)

**Step 5: Testar que o Router classifica corretamente**

Verificar no log `DEBUG AI: Decision for '...' is ...`:
- `"o que é adubação verde"` → `SIMPLE_AGRO_QUERY`
- `"como manejar ferrugem na soja"` → `SIMPLE_AGRO_QUERY`
- `"quais fungicidas para ferrugem na soja"` → `ORCHESTRATOR_QUERY`
- `"ferrugem na soja, como tratar e que produto usar"` → `ORCHESTRATOR_QUERY`

---

## Resumo dos arquivos alterados

| Arquivo | Tipo de mudança |
|---|---|
| `AgrofitTools.java` | Remover método `searchCultura` |
| `AgrofitWorker.java` | Simplificar SYSTEM_PROMPT |
| `RouteDecision.java` | Remove 3 rotas, adiciona `SIMPLE_AGRO_QUERY` |
| `AiConfig.java` | Novo prompt do Router (2 categorias agronômicas) |
| `AiService.java` | Remover injeções e cases das 3 rotas individuais |
| `OrchestratorWorker.java` | Reescrever SYSTEM_PROMPT com pipeline de 3 steps |
| `RouteDecisionTest.java` | **Novo** — testa enum values |
