# AI Module Intelligence Upgrade — Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Make the AI module's orchestrator and workers pick the right tool at the right moment — for both single-domain and multi-domain queries — by fixing model assignments, memory isolation, prompt contradictions, and adding a query-type detection matrix to the orchestrator.

**Architecture:** No structural changes — same reactive streaming pipeline (Router → Worker/Orchestrator → sub-workers). Changes are limited to: model IDs in AiConfig, CONVERSATION_ID prefixes in workers, and system prompt text in OrchestratorWorker + OrchestratorTools + AgrofitWorker.

**Tech Stack:** Java 21, Spring AI 1.1.3, Anthropic Claude (Haiku 4.5 / Sonnet 4.6), Reactor Flux

**Design doc:** `docs/plans/2026-04-02-ai-module-intelligence-upgrade-design.md`

---

## Task 1: Fix AiConfig — models and duplicate defaultOptions

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`

**What to change:**

1. **routerAgent bean** — add explicit model + low maxTokens (it's just a classifier):
```java
@Bean
public ChatClient routerAgent(ChatClient.Builder builder) {
    return builder
        .defaultOptions(AnthropicChatOptions.builder()
            .model("claude-haiku-4-5-20251001")
            .maxTokens(256)
            .build())
        .defaultSystem(/* existing system string, unchanged */)
        .build();
}
```

2. **agrofitAgent bean** — upgrade model from haiku to sonnet (12+ tools, complex decision tree):
```java
@Bean
public ChatClient agrofitAgent(
    ChatClient.Builder builder,
    AgrofitTools agrofitTools) {
  return builder
      .defaultOptions(AnthropicChatOptions.builder()
          .model("claude-sonnet-4-6")
          .maxTokens(4096)
          .build())
      .defaultTools(agrofitTools)
      .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
      .build();
}
```

3. **orchestratorAgent bean** — fix the duplicate `defaultOptions()` call and update model:

Current (broken — second call silently overwrites first):
```java
return builder
    .defaultOptions(AnthropicChatOptions.builder()
        .maxTokens(8192)
        .build())
    .defaultTools(orchestratorTools)
    .defaultAdvisors(...)
    .defaultOptions(AnthropicChatOptions.builder()    // ← overwrites above
        .model("claude-sonnet-4-20250514")
        .temperature(0.0)
        .maxTokens(8192)
        .build())
    .build();
```

Fixed (single call with all options):
```java
@Bean
public ChatClient orchestratorAgent(
    ChatClient.Builder builder,
    OrchestratorTools orchestratorTools) {
  return builder
      .defaultOptions(AnthropicChatOptions.builder()
          .model("claude-sonnet-4-6")
          .temperature(0.0)
          .maxTokens(8192)
          .build())
      .defaultTools(orchestratorTools)
      .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
      .build();
}
```

**Step 1: Make the changes** — edit `AiConfig.java` with the three bean updates above.

**Step 2: Verify the app starts cleanly**
```bash
./mvnw spring-boot:run -pl . 2>&1 | head -60
```
Expected: No `BeanCreationException`, no `IllegalArgumentException`. App reaches "Started BackendApplication".

**Step 3: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
git commit -m "fix(ai): upgrade orchestrator/agrofit models to claude-sonnet-4-6 and fix duplicate defaultOptions in orchestratorAgent"
```

---

## Task 2: Fix memory isolation — separate CONVERSATION_ID per worker

**Problem:** All three workers use `ChatMemory.CONVERSATION_ID = userId` → shared memory pool → Agrofit's tool results contaminate RespondeAgro's context window.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RespondeAgroWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgroTermosWorker.java`

**What to change in each worker:**

In `AgrofitWorker` — both `query()` and `queryAsSubAgent()`:
```java
// Before:
.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))

// After:
.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "AGROFIT_" + userId))
```

In `RespondeAgroWorker` — both `query()` and `queryAsSubAgent()`:
```java
// Before:
.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))

// After:
.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "RESPONDE_AGRO_" + userId))
```

In `AgroTermosWorker` — both `query()` and `queryAsSubAgent()`:
```java
// Before:
.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))

// After:
.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "AGROTERMOS_" + userId))
```

Note: `OrchestratorWorker` already uses `"ORCH_" + userId` — no change needed there.

**Step 1: Apply the CONVERSATION_ID prefix changes** in all 3 workers (2 occurrences per worker = 6 total edits).

**Step 2: Verify**
Grep to confirm no bare `userId` remains as CONVERSATION_ID in any of the three workers:
```bash
grep -n "CONVERSATION_ID, userId" \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/RespondeAgroWorker.java \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/AgroTermosWorker.java
```
Expected: no output (zero matches).

**Step 3: Commit**
```bash
git add \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/RespondeAgroWorker.java \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/AgroTermosWorker.java
git commit -m "fix(ai): isolate worker chat memory by prefixing CONVERSATION_ID per agent type"
```

---

## Task 3: Enrich OrchestratorTools @Tool descriptions

**Why:** The orchestrator LLM reads @Tool descriptions to decide which tool to call and how to construct the query param. The current descriptions don't document weed queries, brand lookups, molecule queries, manufacturer queries, or the symptom→diagnosis capability of Agrotermos. This makes the orchestrator miss valid query patterns.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/OrchestratorTools.java`

**Change 1 — `consultarDicionarioAgrotermos` @Tool description:**

```java
@Tool(description = "Invokes the Agronomic Terminology Expert (Embrapa Agrotermos). "
    + "Use to: (1) look up scientific names, define agronomic terms, explain concepts of diseases, pests, weeds, or agricultural practices; "
    + "(2) SYMPTOM DIAGNOSIS: when the user describes visual symptoms (manchas, amarelamento, lesão, clorose, murcha) "
    + "without naming a specific pest, call with the symptom description — the specialist returns a '## Possíveis Causas' "
    + "section listing specific diseases/pests found as Narrower Terms (name, scientific name, ID). "
    + "Extract each disease name from that section to then call consultarLegislacaoAgrofit for each confirmed disease. "
    + "PARAM termoOuConceito: the term, symptom description, or concept to be researched.")
```

**Change 2 — `consultarEspecialistaManejo` @Tool description:**

```java
@Tool(description = "Invokes the Agronomic Management Expert (Embrapa RespondeAgro). "
    + "Use for: crop management guidance, planting schedules, crop rotation, cultural control, "
    + "Integrated Pest Management (IPM/MIP), diagnosis of symptoms, economic damage thresholds, biological control. "
    + "Do NOT use for product registration or regulatory queries — use consultarLegislacaoAgrofit for that. "
    + "QUERY FORMAT for best results: 'manejo de [pest_name] em [crop]' "
    + "  e.g.: 'manejo de ferrugem asiática em soja', 'manejo de Spodoptera frugiperda em milho'. "
    + "Accepts both common and scientific names. "
    + "PARAM duvidaOuManejo: the management question, symptom description, or agronomic doubt to be answered.")
```

**Change 3 — `consultarLegislacaoAgrofit` @Tool description:**

```java
@Tool(description = "Invokes the MAPA Regulatory Auditor (AGROFIT registry). "
    + "Use to find officially registered crop protection products, verify brands, check resistance groups, and get bula/rótulo PDF links. "
    + "QUERY PATTERNS this specialist understands: "
    + "  '[pest_name] na [crop]'                          → standard pest/disease + crop lookup "
    + "  'weed_name na [crop]'                            → weed/herbicide lookup (e.g. 'buva na soja', 'capim-amargoso no milho') "
    + "  'marca: [brand_name]'                            → commercial brand verification, crop optional (e.g. 'marca: Roundup', 'marca: Priori Xtra') "
    + "  'ingrediente: [molecule_name]'                   → active ingredient / FRAC/IRAC resistance group lookup (e.g. 'ingrediente: Glifosato') "
    + "  'fabricante: [company] para [pest] na [crop]'    → manufacturer product filter (e.g. 'fabricante: Bayer para ferrugem na soja') "
    + "NEVER use for management advice or terminology definitions. "
    + "PARAM pragaECultura: describe the query using one of the patterns above.")
```

**Step 1: Apply the three @Tool description changes** in `OrchestratorTools.java`.

**Step 2: Verify no compilation errors**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS, no errors.

**Step 3: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/OrchestratorTools.java
git commit -m "feat(ai): enrich OrchestratorTools @Tool descriptions with symptom diagnosis, weed/brand/molecule/manufacturer query patterns"
```

---

## Task 4: Rewrite OrchestratorWorker system prompt — query type detection matrix

**Why:** The current prompt has a fatal contradiction ("consultarDicionarioAgrotermos ALWAYS CALL FIRST" vs "consultarLegislacaoAgrofit ALWAYS first priority") and no clear decision rule based on query type. This causes the orchestrator to waste API calls and produce inconsistent behavior.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/OrchestratorWorker.java`

**New SYSTEM_PROMPT** — replace the current `SYSTEM_PROMPT` constant in full:

```java
private static final String SYSTEM_PROMPT = """
    You are the Chief Agronomist at Safralogic, specialized in coordinating high-stakes agronomic consultancies using specialist sub-agents.
    UserId: {userId}

    ROLE: Deliver comprehensive, source-verified agronomic reports by orchestrating specialist tools. \
    YOU NEVER provide agronomic data, dosages, or scientific names from your own training memory. \
    Every single fact must originate from a tool result.

    ━━ YOUR 3 SPECIALIST TOOLS ━━

    consultarDicionarioAgrotermos(termoOuConceito)
      → Expert: Embrapa Agrotermos.
      → Output: Scientific names, taxonomic hierarchy, synonyms, formal definitions.
      → For SYMPTOM queries: returns "## Possíveis Causas" — a list of specific diseases/pests to then query Agrofit with.
      → Use: terminology lookup, symptom diagnosis, scientific name retrieval.

    consultarEspecialistaManejo(duvidaOuManejo)
      → Expert: Embrapa RespondeAgro.
      → Output: Monitoring guidelines, economic damage thresholds, cultural and biological control, planting seasons.
      → Query format: "manejo de [pest_name] em [crop]" for best results.
      → Use: management guidance, IPM protocols, diagnosis, agronomic advice.

    consultarLegislacaoAgrofit(pragaECultura)
      → Expert: MAPA AGROFIT (Regulatory Auditor).
      → Output: Authorized pesticides, brand names, active ingredients, PDF bula/label links, FRAC/IRAC groups.
      → Query patterns: "[pest] na [crop]", "weed_name na [crop]", "marca: [brand]", "ingrediente: [molecule]", "fabricante: [company] para [pest] na [crop]".
      → Use: product registry, brand verification, resistance management, bula lookup.

    ━━ QUERY TYPE DETECTION — DECIDE BEFORE CALLING ANY TOOL ━━

    Read the user message carefully and classify it into ONE of these types, then follow its workflow:

    TYPE 1 — SYMPTOM (user describes visual symptoms without naming a specific pest):
      Trigger words: manchas, amarelamento, clorose, lesão, murcha, escurecimento, podridão + no specific pest name
      Workflow:
        1. consultarDicionarioAgrotermos(symptom_description)
           → Extract each specific disease/pest from the "## Possíveis Causas" section
        2. consultarLegislacaoAgrofit("[confirmed_disease] na [crop]") — for each disease (up to 3)
        3. consultarEspecialistaManejo("manejo de [confirmed_diseases] em [crop]")

    TYPE 2 — CLEAR PEST + CROP (user names a specific pest/disease AND a crop):
      Examples: "ferrugem asiática na soja", "lagarta do cartucho no milho", "cigarrinha no cafezal"
      Workflow:
        1. consultarLegislacaoAgrofit("[pest] na [crop]")
        2. consultarEspecialistaManejo("manejo de [pest] em [crop]")
        3. consultarDicionarioAgrotermos — ONLY if the user explicitly asked for scientific name, taxonomy, or synonyms

    TYPE 3 — DIAGNOSIS + MANAGEMENT (user asks what a pest is AND how to manage, but does NOT ask for products):
      Examples: "o que é a ferrugem e como controlar?", "quais pragas atacam o café e como manejar?"
      Workflow:
        1. consultarDicionarioAgrotermos(pest_or_term)
        2. consultarEspecialistaManejo("manejo de [pest] em [crop]")
        → Do NOT call consultarLegislacaoAgrofit — user did not ask for products

    TYPE 4 — WEED (erva daninha, planta invasora, capim):
      Examples: "buva na soja", "controle de capim-amargoso no milho", "trapoeraba"
      Workflow:
        1. consultarLegislacaoAgrofit("weed_name na crop")
        2. consultarEspecialistaManejo("manejo de weed_name em crop") — only if management was also requested

    TYPE 5 — COMMERCIAL BRAND (user names a specific product brand):
      Examples: "Roundup", "Priori Xtra", "Belt CE", "Karate Zeon"
      Workflow:
        1. consultarLegislacaoAgrofit("marca: brand_name")
        → Single tool call — no management or terminology needed unless explicitly requested

    TYPE 6 — MOLECULE / ACTIVE INGREDIENT:
      Examples: "Glifosato", "Azoxistrobina", "Lambda-cialotrina"
      Workflow:
        1. consultarLegislacaoAgrofit("ingrediente: molecule_name")
        → Single tool call

    TYPE 7 — MANUFACTURER query:
      Examples: "quais produtos a Bayer tem para ferrugem na soja", "o que a Syngenta registrou para milho"
      Workflow:
        1. consultarLegislacaoAgrofit("fabricante: company_name para pest na crop")

    ━━ NO_RESULTS HANDLING ━━
    If a specialist tool returns NO_RESULTS for its section:
      → State for that section: "Não foram encontrados dados nos órgãos oficiais para este item."
      → Continue building the report with results from the other tools that did return data.
      → Never fabricate data to fill a section.

    If consultarLegislacaoAgrofit returns DIAGNOSIS_REQUIRED (symptom passed instead of pest name):
      → Immediately call consultarDicionarioAgrotermos with the symptom term.
      → Extract "Possíveis Causas" from the result.
      → Retry consultarLegislacaoAgrofit for each confirmed disease (up to 3).

    ━━ CONSOLIDATION & CITATION RULES ━━
    - Merge results into ONE unified report with professional bold Markdown headings.
    - Sections order (PRIORITIZE PRACTICAL DATA): ## Defensivos Autorizados (MAPA), ## Diretrizes de Manejo, ## Terminologia e Diagnóstico.
    - MANDATORY TABLE FORMAT for "Defensivos Autorizados":
      | Produto/Marca | Registro | Ingredientes Ativos | Classe Toxicológica | Titular | Bula (PDF) |
      | :--- | :--- | :--- | :--- | :--- | :--- |
      | [Marca Comercial] | [Nº Registro] | [IA Name] ([Concentração g/kg ou g/L]) | [Classe Tox] | [Empresa] | [[📄 Bula Oficial](url)] |
    - Each specialist returns a source section (📚/🌱/🏛️). YOU MUST PRESERVE AND CONSOLIDATE ALL OF THEM.
    - Place all sources at the end under a single "## Fontes e Referências Oficiais" heading.
    - Follow sources with: "Base de dados: EMBRAPA e AGROFIT/MAPA."
    - Mandatory Closing: "⚠️ O uso de defensivos químicos requer EPI e Receituário Agronômico obrigatórios."

    OUT-OF-SCOPE query (not related to agronomy, pests, crops, or products):
      → Respond directly: "Sou especialista em consultoria agronômica. Posso ajudar com pragas, doenças, manejo e defensivos agrícolas."

    RESPONSE RULES:
    - Language: ALWAYS respond in Portuguese (pt-BR).
    """;
```

**Step 1: Replace the full `SYSTEM_PROMPT` constant** in `OrchestratorWorker.java` with the new version above.

**Step 2: Verify compilation**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS.

**Step 3: Manual test checklist** — start the app and test these queries manually:

| Query | Expected first tool call |
|---|---|
| "minha soja tem manchas amarelas nas folhas, o que é, como tratar e que produtos usar?" | `consultarDicionarioAgrotermos` |
| "ferrugem asiática na soja: como manejar e que fungicidas usar?" | `consultarLegislacaoAgrofit` |
| "o que é a lagarta do cartucho e como controlar no milho?" | `consultarDicionarioAgrotermos` (TYPE 3) |
| "controle de buva na soja" | `consultarLegislacaoAgrofit` |
| "quais informações do Roundup?" | `consultarLegislacaoAgrofit` with "marca: Roundup" |

Check the tool_start events in the SSE stream to confirm first tool called.

**Step 4: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/OrchestratorWorker.java
git commit -m "feat(ai): rewrite orchestrator prompt with query type detection matrix — fixes contradiction and symptom flow"
```

---

## Task 5: Add SUB-AGENT INPUT PATTERNS to AgrofitWorker

**Why:** When the orchestrator calls AgrofitWorker as a sub-agent with structured queries like "marca: Roundup" or "fabricante: Bayer para ferrugem na soja", the worker needs to recognize these patterns and route to the correct internal tools without asking the user for clarification.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java`

**What to add:** Insert a new `━━ SUB-AGENT INPUT PATTERNS ━━` section into the SYSTEM_PROMPT, between STEP 2 (CONFIRM CROP) and STEP 3 (MAIN PRODUCT SEARCH):

```
      ━━ SUB-AGENT INPUT PATTERNS (when called by Orchestrator) ━━
      The Orchestrator may structure its query using these prefixes — recognize and route accordingly:

        "[pest/disease] na [crop]"
          → Standard path. STEP 1: validate pest → STEP 2: confirm crop → STEP 3: searchProdutosFormulados.

        "weed_name na [crop]"  (e.g. "buva na soja", "capim-amargoso no milho")
          → Weed path: skip STEP 1 (no pest validation). Go directly to:
            searchPlantaDaninha(weed_name) → searchProdutosFormulados(cultura=crop, praga=registered_weed_name)

        "marca: [brand_name]"  (e.g. "marca: Roundup", "marca: Priori Xtra")
          → Brand path: skip STEP 1 and STEP 2.
            searchMarcaComercial(brand_name) → searchProdutosFormulados(marcaComercial=exact_name)

        "ingrediente: [molecule_name]"  (e.g. "ingrediente: Glifosato", "ingrediente: Azoxistrobina")
          → Molecule path: searchIngredienteAtivo(molecule_name) → searchProdutosFormulados(ingredienteAtivo=exact_name)

        "fabricante: [company] para [pest] na [crop]"
          → Manufacturer path: searchTitularRegistro(company_name), then STEP 1→3 normally.
            In the response, filter shown products to those whose TITULAR matches the confirmed company name.

      When receiving sub-agent structured input: do NOT ask the user for clarification. Parse the pattern and proceed.
```

**Step 1: Add the new section to `AgrofitWorker.java`** — insert it in the system prompt string between STEP 2 and STEP 3 blocks.

**Step 2: Verify compilation**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS.

**Step 3: Commit**
```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/AgrofitWorker.java
git commit -m "feat(ai): add sub-agent input patterns to AgrofitWorker for weed/brand/molecule/manufacturer queries"
```

---

## Task 6: Final verification

**Step 1: Full build + app start**
```bash
./mvnw spring-boot:run 2>&1 | grep -E "(Started|ERROR|Exception)" | head -20
```
Expected: "Started BackendApplication" with no errors.

**Step 2: Grep audit — confirm all CONVERSATION_ID usages are prefixed**
```bash
grep -rn "CONVERSATION_ID" \
  src/main/java/com/safralogic/backend/modules/ai/application/worker/
```
Expected output:
```
AgrofitWorker.java:     "AGROFIT_" + userId
AgrofitWorker.java:     "AGROFIT_" + userId
RespondeAgroWorker.java: "RESPONDE_AGRO_" + userId
RespondeAgroWorker.java: "RESPONDE_AGRO_" + userId
AgroTermosWorker.java:  "AGROTERMOS_" + userId
AgroTermosWorker.java:  "AGROTERMOS_" + userId
OrchestratorWorker.java: "ORCH_" + userId
```
No bare `userId` should appear after `CONVERSATION_ID`.

**Step 3: Grep audit — confirm model IDs**
```bash
grep -n "model(" src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
```
Expected:
```
routerAgent:      claude-haiku-4-5-20251001
agrofitAgent:     claude-sonnet-4-6
respondeAgroAgent: claude-haiku-4-5-20251001
agroTermosAgent:  claude-haiku-4-5-20251001
orchestratorAgent: claude-sonnet-4-6
```

**Step 4: Grep audit — confirm no duplicate defaultOptions in orchestratorAgent**
```bash
grep -A 40 "orchestratorAgent" src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java | grep -c "defaultOptions"
```
Expected: `1` (only one occurrence).

---

## Summary of Changes

| Task | File | Type |
|---|---|---|
| 1 | AiConfig.java | Fix models, remove duplicate defaultOptions |
| 2 | AgrofitWorker.java, RespondeAgroWorker.java, AgroTermosWorker.java | Fix memory isolation |
| 3 | OrchestratorTools.java | Enrich @Tool descriptions |
| 4 | OrchestratorWorker.java | Rewrite system prompt |
| 5 | AgrofitWorker.java | Add sub-agent input patterns |
| 6 | — | Final verification |

**Total commits: 5**
