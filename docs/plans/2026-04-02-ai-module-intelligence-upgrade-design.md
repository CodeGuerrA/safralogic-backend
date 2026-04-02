# AI Module Intelligence Upgrade — Design

**Date:** 2026-04-02
**Scope:** AI module only — workers, orchestrator, prompts, models, memory

---

## Problem Summary

Seven concrete bugs found in the current architecture:

1. **Contradiction in OrchestratorWorker prompt**: "Agrotermos ALWAYS CALL FIRST" vs "Agrofit is ALWAYS first priority" — LLM is inconsistent.
2. **Inefficient symptom flow**: Agrofit is called first on symptoms, always fails with DIAGNOSIS_REQUIRED, then falls back to Agrotermos. One wasted API call per symptom query.
3. **Outdated orchestrator model**: `claude-sonnet-4-20250514` should be `claude-sonnet-4-6`.
4. **Shared memory between workers**: All workers use `userId` as CONVERSATION_ID, causing cross-contamination (Agrofit history bleeds into RespondeAgro context).
5. **Orchestrator is blind to full Agrofit capabilities**: Weed queries, brand lookups, manufacturer queries, resistance groups (FRAC/IRAC/HRAC) are not documented in the OrchestratorTools `@Tool` descriptions.
6. **Router agent has no model specified**: Uses builder default instead of haiku.
7. **`orchestratorAgent` has duplicate `defaultOptions()` call**: Second call silently overwrites the first.

---

## Architecture (unchanged)

```
User → AiService → RouterWorker (classifier)
         ├── AGROFIT_QUERY       → AgrofitWorker (direct)
         ├── RESPONDE_AGRO_QUERY → RespondeAgroWorker (direct)
         ├── AGROTERMOS_QUERY    → AgroTermosWorker (direct)
         └── ORCHESTRATOR_QUERY  → OrchestratorWorker
                  ├── consultarLegislacaoAgrofit  → AgrofitWorker (sub-agent)
                  ├── consultarEspecialistaManejo → RespondeAgroWorker (sub-agent)
                  └── consultarDicionarioAgrotermos → AgroTermosWorker (sub-agent)
```

No streaming, no reactive, no Java wiring changes. Only prompts, models, and memory keys.

---

## Design

### 1. Model Assignments (AiConfig.java)

| Agent | Current | New | Reason |
|---|---|---|---|
| routerAgent | not set | `claude-haiku-4-5-20251001` | Pure classification, minimal tokens (256 max) |
| orchestratorAgent | `claude-sonnet-4-20250514` | `claude-sonnet-4-6` | Fix outdated model ID |
| agrofitAgent | `claude-haiku-4-5-20251001` | `claude-sonnet-4-6` | 12+ tools, 4-step decision tree — needs stronger reasoning |
| respondeAgroAgent | `claude-haiku-4-5-20251001` | unchanged | 1 tool, simple retry logic |
| agroTermosAgent | `claude-haiku-4-5-20251001` | unchanged | 2 tools, conditional step |

Also: remove the duplicate `defaultOptions()` call in `orchestratorAgent` bean.

### 2. Memory Isolation (all workers)

**Problem:** All workers use `ChatMemory.CONVERSATION_ID = userId` → shared memory pool.

**Fix:** Each worker uses a prefixed key:
- `AgrofitWorker`: `"AGROFIT_" + userId`
- `RespondeAgroWorker`: `"RESPONDE_AGRO_" + userId`
- `AgroTermosWorker`: `"AGROTERMOS_" + userId`
- `OrchestratorWorker`: `"ORCH_" + userId` (already done)

Apply to both `query()` and `queryAsSubAgent()` in each worker.

### 3. OrchestratorWorker — SYSTEM_PROMPT redesign

**Remove:** The contradictory statements about which tool is "always first".

**Add: QUERY TYPE DETECTION MATRIX** (the orchestrator must classify the query before calling any tool):

```
QUERY TYPE → TOOL CALL ORDER

SYMPTOM (user describes symptoms — manchas, amarelamento, lesão, clorose, murcha — without naming a specific pest):
  1. consultarDicionarioAgrotermos(symptom_description)
     → Extracts "Possíveis Causas" list (specific diseases/pests as Narrower Terms)
  2. consultarLegislacaoAgrofit for each confirmed disease (up to 3)
  3. consultarEspecialistaManejo with confirmed disease names

CLEAR PEST + CROP (user provides a specific pest/disease name AND a crop):
  1. consultarLegislacaoAgrofit("[pest] na [crop]")
  2. consultarEspecialistaManejo("manejo de [pest] em [crop]")
  3. consultarDicionarioAgrotermos — ONLY if scientific name, taxonomy, or synonyms were explicitly requested

DIAGNOSIS + MANAGEMENT (user asks "what is it + how to manage" but NOT for products):
  1. consultarDicionarioAgrotermos
  2. consultarEspecialistaManejo
  → Skip consultarLegislacaoAgrofit entirely

WEED (erva daninha, planta invasora, capim):
  1. consultarLegislacaoAgrofit("weed_name na crop")  [worker routes internally to weed database]
  2. consultarEspecialistaManejo if management was requested

COMMERCIAL BRAND query ("Roundup", "Priori Xtra", "Belt"):
  1. consultarLegislacaoAgrofit("marca: brand_name")  [no crop needed]

MOLECULE / ACTIVE INGREDIENT ("Glifosato", "Azoxistrobina"):
  1. consultarLegislacaoAgrofit("ingrediente: molecule_name")

MANUFACTURER query ("produtos da Bayer", "o que a Syngenta tem"):
  1. consultarLegislacaoAgrofit("fabricante: company_name para pest na crop")

RESISTANCE MANAGEMENT / FRAC/IRAC groups:
  1. consultarLegislacaoAgrofit("[pest] na [crop]")  [worker returns mode of action groups]
  2. consultarEspecialistaManejo for IPM rotation advice if requested
```

**Keep:** NO_RESULTS handling, consolidation rules, citation rules, table format — these are already well-designed.

### 4. OrchestratorTools.java — @Tool Description Enhancements

**consultarLegislacaoAgrofit** — add query pattern documentation:
```
QUERY PATTERNS this specialist understands:
- "[pest_name] na [crop]"          → standard pest+crop lookup
- "weed_name na [crop]"           → weed herbicide lookup (worker routes internally)
- "marca: [brand_name]"           → commercial brand verification (crop optional)
- "ingrediente: [molecule_name]"  → active ingredient / resistance group lookup
- "fabricante: [company] para [pest] na [crop]" → manufacturer product filter
- FRAC/IRAC/HRAC groups are returned automatically in product results
```

**consultarDicionarioAgrotermos** — add symptom diagnosis documentation:
```
SYMPTOM DIAGNOSIS: When user describes visual symptoms (manchas, amarelamento, lesão, clorose)
without naming a specific pest, call with the symptom description. The specialist returns a
"## Possíveis Causas" section with a list of specific diseases/pests (name + ID + scientific name).
Extract each disease name from this section to then call consultarLegislacaoAgrofit for each.
```

**consultarEspecialistaManejo** — add query format guidance:
```
For best results, use format: "manejo de [pest_name] em [crop]"
Accepts both common names and scientific names. Covers: monitoring, economic damage thresholds,
IPM protocols, biological control, cultural practices, planting season guidance.
```

### 5. AgrofitWorker — SUB-AGENT INPUT PATTERNS section

Add after STEP 2 (CONFIRM CROP), before STEP 3:

```
SUB-AGENT INPUT PATTERNS (when called by Orchestrator):
  "[pest/disease] na [crop]"                    → standard path (Step 1 → 2 → 3)
  "weed_name na [crop]"                         → detected as weed → searchPlantaDaninha
  "marca: [brand_name]"                         → brand path → searchMarcaComercial → Step 3
  "ingrediente: [molecule_name]"                → searchIngredienteAtivo → Step 3
  "fabricante: [company] para [pest] na [crop]" → searchTitularRegistro; then Step 1→3; filter by titular
```

This avoids the worker asking the user for clarification when the orchestrator already provided structured input.

### 6. RespondeAgroWorker & AgroTermosWorker — Minor fixes

- Fix CONVERSATION_ID prefix (memory isolation)
- No prompt changes needed — both are already well-designed for their roles

---

## Files Changed

| File | Change Type |
|---|---|
| `AiConfig.java` | Model updates, fix duplicate defaultOptions |
| `OrchestratorWorker.java` | Rewrite SYSTEM_PROMPT (query type matrix, remove contradiction) |
| `OrchestratorTools.java` | Enrich @Tool descriptions (3 tools) |
| `AgrofitWorker.java` | Add SUB-AGENT INPUT PATTERNS section, fix memory key |
| `RespondeAgroWorker.java` | Fix memory key prefix |
| `AgroTermosWorker.java` | Fix memory key prefix |

**Files NOT changed:** AgrofitTools.java, RespondeAgroApiTools.java, AgroTermosTools.java, RouterWorker.java, AiService.java, ToolCallEventBus.java, AiController.java.

---

## Success Criteria

- Symptom query ("manchas amarelas na soja") → Agrotermos called FIRST (not Agrofit)
- Clear pest+crop query → Agrofit called FIRST without Agrotermos warmup
- Brand query ("Roundup") → only Agrofit called, no crop needed
- Weed query ("buva na soja") → only Agrofit called, worker routes to searchPlantaDaninha internally
- Diagnosis-only query → Agrotermos + RespondeAgro, Agrofit NOT called
- Manufacturer query ("produtos da Bayer") → Agrofit called with fabricante pattern
- No memory cross-contamination between workers for same userId
