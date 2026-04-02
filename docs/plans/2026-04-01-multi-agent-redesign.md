# Multi-Agent Redesign — SafraLogic AI Module

**Date:** 2026-04-01  
**Status:** Approved  
**Scope:** AI module — workers, router, orchestrator tools, memory

---

## Problem Statement

The current multi-agent system has 4 defects that cause token waste and incorrect behavior:

1. **Dead router categories** — `AGROFIT_QUERY`, `AGROTERMOS_QUERY`, `RESPONDE_AGRO_QUERY` are defined in the router system prompt but missing from `RouteDecision` enum. All agronomic queries silently fall through to `ORCHESTRATOR_QUERY`, even simple single-domain questions. This burns Orchestrator tokens unnecessarily and risks hitting the 30k tokens/minute rate limit.

2. **Shared memory across users** — `OrchestratorTools` calls sub-workers with `userId = "SYSTEM_ORCHESTRATOR"` (hardcoded). All users share the same memory context for sub-agent calls.

3. **Inner tool events discarded** — Events from inner tools (`searchTermoParcial`, `searchAgroKnowledge`, `searchProdutosFormulados`) are filtered out before reaching the frontend. Users see no activity feedback during Orchestrator calls.

4. **`OrchestratorTools` uses `@Description` (wrong annotation)** — Should use `@Tool` with `ToolContext` to participate in the Spring AI tool calling pipeline properly and to access context values (`requestId`, `userId`).

---

## Solution: Approach A + Interface Element from B

Surgical fixes targeting each defect. Extract a common `AgentWorker` interface to avoid duplicate method signatures across 3 workers.

---

## Architecture

### Routing (token economy)

Simple single-domain questions route directly to the specialist worker, bypassing the Orchestrator entirely:

```
AGROTERMOS_QUERY    → AgroTermosWorker.query(message, userId)
AGROFIT_QUERY       → AgrofitWorker.query(message, userId)
RESPONDE_AGRO_QUERY → RespondeAgroWorker.query(message, userId)
ORCHESTRATOR_QUERY  → OrchestratorWorker.query(message, userId)
```

Multi-domain or ambiguous questions go to the Orchestrator, which decides which specialists to invoke.

### `AgentWorker` Interface

```java
public interface AgentWorker {
    // Direct mode: worker owns the sink, emits events + text to frontend
    Flux<String> query(String message, String userId);

    // Sub-agent mode: called by OrchestratorTools
    // Uses parentRequestId so inner tool events flow to the outer sink
    // Does NOT create a new sink, does NOT complete the parent's sink
    Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId);
}
```

Implemented by: `AgroTermosWorker`, `AgrofitWorker`, `RespondeAgroWorker`.

### Context Propagation

`OrchestratorWorker` adds `userId` to `toolContext`:

```java
.toolContext(Map.of("requestId", requestId, "userId", userId))
```

`OrchestratorTools` uses `@Tool` + `ToolContext` to extract both values and pass them to sub-workers:

```java
@Tool(description = "...")
public String consultarDicionarioAgrotermos(String termoOuConceito, ToolContext ctx) {
    String requestId = ExtractUtils.extractRequestId(ctx);
    String userId = (String) ctx.getContext().get("userId");
    return extractTextOnly(agroTermosWorker.queryAsSubAgent(termoOuConceito, userId, requestId));
}
```

### Event Propagation

In `queryAsSubAgent`, the worker uses `parentRequestId` in `toolContext`. Inner tools (e.g., `searchTermoParcial`) call `toolCallEventBus.emit(parentRequestId, event)`, which writes to the **outer sink**. Events flow to the frontend.

`extractTextOnly` in `OrchestratorTools` still filters `{"event":...}` chunks from the text stream (events already went to the outer sink directly — no double-emit).

### Memory

`AiConfig` bean is unchanged. Memory isolation works via `CONVERSATION_ID`:

| Context | CONVERSATION_ID |
|---|---|
| Direct call (any specialist) | `userId` |
| Sub-agent call via Orchestrator | `userId` (fixed — was `"SYSTEM_ORCHESTRATOR"`) |
| Orchestrator itself | `"ORCH_" + userId` |

Each worker maintains independent per-user history (max 8 messages each).

---

## Complete Flow Example

**Simple query:** `"o que é ferrugem asiática?"`
```
Router → AGROTERMOS_QUERY
AiService → AgroTermosWorker.query(msg, userId)
Frontend: [tool_start:searchTermoParcial] → [tool_done] → text
LLM calls: 1 (AgroTermos agent)
```

**Multi-domain query:** `"lagarta no milho, o que é, como manejar e quais produtos?"`
```
Router → ORCHESTRATOR_QUERY
AiService → OrchestratorWorker.query(msg, userId)
  LLM decides: consultarDicionario + consultarManejo + consultarAgrofit
  Each tool: queryAsSubAgent(msg, userId, outerRequestId)
Frontend:
  [tool_start:consultarDicionario]
    [tool_start:searchTermoParcial] [tool_done]
  [tool_done:consultarDicionario]
  [tool_start:consultarManejo]
    [tool_start:searchAgroKnowledge] [tool_done]
  [tool_done:consultarManejo]
  [tool_start:consultarAgrofit]
    [tool_start:searchPragaNomeComum] [tool_done]
    [tool_start:searchProdutosFormulados] [tool_done]
  [tool_done:consultarAgrofit]
  → consolidated text from Orchestrator
LLM calls: 1 (Orchestrator) + up to 3 (specialists, blocking)
```

---

## Files to Change

| File | Change |
|---|---|
| `RouteDecision.java` | Add `AGROTERMOS_QUERY`, `AGROFIT_QUERY`, `RESPONDE_AGRO_QUERY` |
| `RouterWorker.java` | Add 3 `if (trimmed.contains(...))` checks |
| `AiService.java` | Add 3 cases in `classifyAndRoute` switch |
| `AgentWorker.java` | **New** — interface with `query` + `queryAsSubAgent` |
| `AgroTermosWorker.java` | Implement `AgentWorker`, add `queryAsSubAgent` |
| `AgrofitWorker.java` | Implement `AgentWorker`, add `queryAsSubAgent` |
| `RespondeAgroWorker.java` | Implement `AgentWorker`, add `queryAsSubAgent` |
| `OrchestratorWorker.java` | Add `userId` to `toolContext` |
| `OrchestratorTools.java` | `@Description` → `@Tool`, add `ToolContext`, use `queryAsSubAgent` |
| `AiConfig.java` | No change |
| `ToolCallEventBus.java` | No change |

---

## Constraints

- `queryAsSubAgent` MUST NOT call `toolCallEventBus.complete(parentRequestId)` — the outer worker owns the sink lifecycle
- `queryAsSubAgent` MUST pass `parentRequestId` in `toolContext` so inner `@Tool` methods emit to the correct sink
- `OrchestratorTools.extractTextOnly` filters `{"event":...}` chunks — events reach frontend via the shared sink, not via text stream
- Memory uses the real `userId` in both direct and sub-agent modes
