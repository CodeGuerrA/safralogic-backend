# Codebase Concerns

**Analysis Date:** 2026-03-09

---

## Tech Debt

**Spring AI Milestone Build (1.0.0-M6):**
- Issue: The AI module depends on `spring-ai-bom` version `1.0.0-M6`, a milestone release with unstable APIs. The `AssistantMessage.getText()`, `ChatClient.Builder.defaultTools()`, and `SyncMcpToolCallbackProvider` signatures are milestone-only and may break on upgrade to GA.
- Files: `pom.xml`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpClientConfig.java`
- Impact: Upgrading Spring AI to GA will require API surface changes across the entire AI module.
- Fix approach: Track Spring AI release notes; upgrade to GA milestone-by-milestone and test each `ChatClient` builder call.

**`spring.jpa.hibernate.ddl-auto=update` in Production Config:**
- Issue: `application.properties` uses `ddl-auto=update`, which auto-alters the schema at startup. This is dangerous in a production environment where migrations should be controlled.
- Files: `src/main/resources/application.properties` (line 8)
- Impact: Accidental schema mutations on deployment; no migration history; hard to roll back.
- Fix approach: Switch to `validate` for production; introduce Flyway or Liquibase for schema migrations.

**`spring.jpa.show-sql=true` in Base Config:**
- Issue: SQL logging is enabled in the shared `application.properties` rather than only in a dev profile. This leaks SQL to production logs and degrades performance.
- Files: `src/main/resources/application.properties` (line 9)
- Impact: Performance overhead and potentially sensitive data in logs.
- Fix approach: Move `show-sql=true` to an `application-dev.properties` profile.

**`AgriculturalLibraryController.create()` Missing `@PostMapping` Annotation:**
- Issue: The `create()` method in `AgriculturalLibraryController` has no HTTP mapping annotation (`@PostMapping`). The method has `@RequestBody @Valid AgriculturalLibraryRequest` and the correct signature but will never be invoked by any HTTP request.
- Files: `src/main/java/com/safralogic/backend/modules/agrilibrary/api/controller/AgriculturalLibraryController.java` (line 34)
- Impact: The create-library-item feature is silently broken. No 404 is returned — the endpoint does not exist at all.
- Fix approach: Add `@PostMapping` and `@ResponseStatus(HttpStatus.CREATED)` to the method.

**`DesactiveUserOrchestrator` Naming Typo:**
- Issue: The class is named `DesactiveUserOrchestrator` (incorrect English/Portuguese hybrid). It is referenced in `UserModuleFacadeImpl` as `deleteUserOrchestrator`, creating a semantic mismatch — the variable name says "delete" but the class name says "desactive" (deactivate).
- Files: `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/DesactiveUserOrchestrator.java`, `src/main/java/com/safralogic/backend/modules/user/application/facade/UserModuleFacadeImpl.java` (line 34)
- Impact: Code readability; misleading intent for developers.
- Fix approach: Rename to `DeactivateUserOrchestrator` and update all references.

**`AgriculturalLibraryPersistenceAdapter` — `active` Field Hardcoded on Save:**
- Issue: In `toJpaEntity()`, `active` is always hardcoded to `true`. If a caller passes an existing entity with `active=false` (e.g., for an update), the active flag will silently be reset to `true`.
- Files: `src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/adapter/AgriculturalLibraryPersistenceAdapter.java` (line 98)
- Impact: Soft-deleted items can be accidentally reactivated on update.
- Fix approach: Map `active` from the domain entity, or make `save` only be called for new entities.

**Dual `ObjectMapper` Instances in AI Module:**
- Issue: Two separate `ObjectMapper` instances are created with `new ObjectMapper()` — one static in `SpringAiAgentAdapter` (line 31) and one local in `McpClientConfig.mcpSseTransport()` (line 37). These bypass the Spring-managed `ObjectMapper` bean (which has custom configuration) and are not shared.
- Files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpClientConfig.java`
- Impact: Inconsistent JSON serialization behavior; wasted resources; the static instance in `SpringAiAgentAdapter` is not thread-safe by default if mutated.
- Fix approach: Inject the Spring-managed `ObjectMapper` bean via constructor injection in both classes.

---

## Known Bugs

**`AgriculturalLibraryController.create()` — Endpoint Unreachable:**
- Symptoms: Attempting to POST to `/api/v1/agricultural-libraries` receives a `405 Method Not Allowed` or `404 Not Found`.
- Files: `src/main/java/com/safralogic/backend/modules/agrilibrary/api/controller/AgriculturalLibraryController.java` (line 34)
- Trigger: Any POST request to create a library item.
- Workaround: None. The endpoint does not exist until `@PostMapping` is added.

**MCP Server Down at Startup Silently Returns Empty Tool List:**
- Symptoms: If the MCP Python server (port 3000) is unavailable when the application starts, `mcpToolCallbacks` returns an empty list. The AI agent initializes with zero MCP tools but no startup failure or alarm is raised. All agronomic technical requests will then receive either empty responses or LLM hallucinations.
- Files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpClientConfig.java` (lines 55-76)
- Trigger: Start the Spring Boot application while the MCP server is down.
- Workaround: Check application logs at startup for "Registradas 0 ferramentas de Agronomia."

**`SaveUserOrchestrator` — Rollback Not Triggered on Email Failure:**
- Symptoms: If `notificationPort.sendWelcomeNotification()` throws an uncaught exception (not a `BusinessException` subclass, e.g., a runtime email service failure), the user is already persisted in DB and Keycloak, but no rollback occurs. The user exists without having received onboarding email.
- Files: `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/SaveUserOrchestrator.java` (lines 47-74)
- Trigger: SMTP failure after user persistence succeeds.
- Workaround: Manually resend the welcome email via a re-trigger mechanism (not currently implemented).

---

## Security Considerations

**All Business Endpoints Publicly Accessible (Missing Authentication):**
- Risk: `SecurityConfig` marks all of `/api/v1/producers/**`, `/api/v1/farms/**`, `/api/v1/fields/**`, and `/api/v1/operations/**` as `permitAll()`. The comments in the file say "ENDPOINTS PRIVADOS (requerem Bearer token JWT)" but the actual `permitAll()` call bypasses authentication for all four modules. Any unauthenticated client can read, create, update, and delete producers, farms, fields, and operations.
- Files: `src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java` (lines 80-91)
- Current mitigation: None. The comment is incorrect; these are completely open.
- Recommendations: Replace `permitAll()` with `authenticated()` for all four module route matchers. Then add `@PreAuthorize` annotations at the method level for any finer-grained role enforcement.

**AI Chat Endpoint Is Unauthenticated:**
- Risk: `/v1/agent/**` is `permitAll()`. Any anonymous caller can send arbitrary messages to the GPT-4o agent, incurring OpenAI API costs.
- Files: `src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java` (line 77)
- Current mitigation: None — no rate limiting, no token-based access control.
- Recommendations: Require authentication for `/v1/agent/**`. Additionally, add input length validation on `AgentChatRequest.mensagem` (`@Size(max = 4000)`) to prevent token abuse.

**No Rate Limiting on AI or Auth Endpoints:**
- Risk: The `/api/v1/auth/forgot-password`, `/api/v1/auth/login`, and `/v1/agent/chat` endpoints have no rate limiting. This exposes the system to brute-force attacks on passwords and to OpenAI API cost abuse through AI endpoint flooding.
- Files: `src/main/java/com/safralogic/backend/modules/user/api/controller/AuthController.java`, `src/main/java/com/safralogic/backend/modules/ai/api/controller/AgentController.java`
- Current mitigation: None.
- Recommendations: Add Bucket4j or Spring Cloud Gateway rate limiting on `/auth/login`, `/auth/forgot-password`, and `/v1/agent/chat`.

**`userId` Passed as Request Parameter in `AgriculturalLibraryController`:**
- Risk: The `findById`, `delete`, and `search` endpoints receive `userId` as a plain `@RequestParam`. This means any authenticated (or unauthenticated, given `permitAll`) caller can query or delete another user's library items simply by guessing a user ID.
- Files: `src/main/java/com/safralogic/backend/modules/agrilibrary/api/controller/AgriculturalLibraryController.java` (lines 49, 77, 91)
- Current mitigation: None — no ownership check against the authenticated principal.
- Recommendations: Extract `userId` from the JWT principal (`Authentication.getName()`) server-side rather than accepting it from the client.

**`KeycloakClientProvider.validateConnection()` Calls `getAccessToken()` on Every Request:**
- Risk: Every call to `getClient()` invokes `client.tokenManager().getAccessToken()` to validate the connection. This is a remote Keycloak call that occurs before every admin operation. Under high load, this creates N additional network calls per second and may expose the admin token in thread-safe boundary violations if client state changes mid-call.
- Files: `src/main/java/com/safralogic/backend/shared/config/keycloak/KeycloakClientProvider.java` (lines 85-92)
- Current mitigation: Double-checked locking limits reconnection, but the validation call itself is unthrottled.
- Recommendations: Cache the validation result with a short TTL (30-60s) or rely on exception-based reconnection instead of proactive polling.

---

## Performance Bottlenecks

**`AgronomicExpertWorker.executeExpertAnalysis()` Is a Blocking Call on `boundedElastic`:**
- Problem: The expert analysis is dispatched via `Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())`. This is correct for offloading blocking work from the reactive thread, but the underlying `chatClient.prompt().call().content()` is a synchronous, potentially multi-second GPT-4o call. Under concurrent requests, the bounded elastic thread pool (default size: 10×CPU) can be exhausted.
- Files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java` (line 168), `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java` (line 242)
- Cause: GPT-4o API calls can take 10-60 seconds. Long-running blocking calls exhaust `boundedElastic`.
- Improvement path: Add a custom `Scheduler` with a larger thread pool for AI tasks, or enforce a connection timeout and LLM response timeout on the `ChatClient`.

**`KeycloakClientProvider.getClient()` Performs Network I/O on Every Invocation:**
- Problem: Described in the security section above. From a performance perspective, calling `getAccessToken()` on every admin operation adds a synchronous HTTP round-trip to Keycloak before the actual admin call.
- Files: `src/main/java/com/safralogic/backend/shared/config/keycloak/KeycloakClientProvider.java` (lines 39-48)
- Cause: No TTL cache on the validation result.
- Improvement path: Cache a `isValid` flag with a `volatile boolean` + timestamp, refreshing only after a configurable interval (e.g., 30 seconds) or on exception.

---

## Fragile Areas

**`isSimpleConversation()` Keyword Matching — Maintenance Burden:**
- Files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java` (lines 186-228)
- Why fragile: The method uses hardcoded Portuguese keyword lists and length checks to classify messages as CATEGORY 1/2/3. Adding new agronomic terms requires manually updating the `technicalTerms` array. Missing a term causes a technical question to be routed through the LLM chat path (expensive) instead of the expert pipeline. The heuristic is also brittle for mixed messages (e.g., "boa tarde, me ajude com calagem").
- Safe modification: Run the classification against existing test messages after any change. Add at minimum one unit test per new term added.
- Test coverage: Zero tests for this method.

**`AgentRoutingFunctions` — Dead Code for CATEGORY 3:**
- Files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/functions/AgentRoutingFunctions.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java`
- Why fragile: `callAgronomicExpert` and `callReviewerAgent` are registered as Spring `@Bean` `Function` tools for the Supervisor LLM. However, for CATEGORY 3 messages, the Java code bypasses the Supervisor entirely and calls `AgronomicExpertWorker.executeExpertAnalysis()` directly. The routing functions exist but are never invoked by the main pipeline. If the system is ever refactored to let the Supervisor actually route, it would silently change behavior because `callReviewerAgent` delegates to `reviewCalculation()` (blocking) instead of `streamReview()` (streaming).
- Safe modification: Do not remove these beans — the Supervisor prompt still references them. Before enabling LLM-based routing, verify that `reviewCalculation()` and `streamReview()` produce identical output.

**`SaveUserOrchestrator` — Manual Distributed Saga Without Transaction Boundary:**
- Files: `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/SaveUserOrchestrator.java`
- Why fragile: The orchestrator manually handles a Keycloak → DB → Email saga with a custom rollback on `UserPersistenceException`. However, unchecked exceptions from the email step (e.g., `NullPointerException` from a misconfigured email template) bypass the rollback entirely. There is also no rollback if `userRollbackPort.performRollback()` itself fails.
- Safe modification: Wrap each step in explicit error handling. Add a compensation mechanism for email failures (dead-letter queue or retry). Add an integration test that simulates each failure point.
- Test coverage: No tests for `SaveUserOrchestrator` directly.

---

## Test Coverage Gaps

**Entire AI Module — Zero Tests:**
- What's not tested: `SpringAiAgentAdapter`, `AgronomicExpertWorker`, `ReviewerAgentWorker`, `AgentRoutingFunctions`, `McpClientConfig`, `AgentService`, `AgentController`, `isSimpleConversation()` logic.
- Files: `src/main/java/com/safralogic/backend/modules/ai/` (entire package — 15 files)
- Risk: Any regression in the routing logic, SSE stream handling, MCP tool callback wrapping, or prompt templates would go undetected.
- Priority: High — this is the core product differentiator.

**`AgriculturalLibrary` Module — Zero Tests:**
- What's not tested: No test files exist for the `agrilibrary` module (controllers, services, facade, persistence adapter).
- Files: `src/main/java/com/safralogic/backend/modules/agrilibrary/` (entire module)
- Risk: The known bug (missing `@PostMapping`) and the hardcoded `active=true` in the persistence adapter would not be caught by automated tests.
- Priority: High — module has known bugs.

**`SaveUserOrchestrator` — Not Tested:**
- What's not tested: Rollback behavior on `UserPersistenceException`, email failure path, success path.
- Files: `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/SaveUserOrchestrator.java`
- Risk: Rollback failure leaves orphaned Keycloak users or missing DB entries.
- Priority: High — involves distributed state across Keycloak and PostgreSQL.

**`OperationController` — HTTP Integration Tests Missing:**
- What's not tested: Only `OperationControllerTest` uses `@WebMvcTest` for a single module (operation), but the test is shallow. Auth integration, security rules, and response body validation are absent.
- Files: `src/test/java/com/safralogic/backend/modules/operation/api/controller/OperationControllerTest.java`
- Risk: Security misconfiguration (all routes `permitAll`) is not caught by any test.
- Priority: Medium.

**`UserController` Tests Use `@ExtendWith(MockitoExtension.class)` Only:**
- What's not tested: Spring Security integration, JWT validation, `@PreAuthorize` enforcement. The tests instantiate `UserController` directly with mocks, bypassing the security layer entirely.
- Files: `src/test/java/com/safralogic/backend/modules/user/api/controller/UserControllerTest.java`
- Risk: `@PreAuthorize("hasRole('DEV')")` enforcement on `createUser` and `reactivateUser` is never verified.
- Priority: Medium.

---

## Scaling Limits

**Single MCP Server (Python, Port 3000) — No Redundancy:**
- Current capacity: One Python process, one port, no load balancing.
- Limit: A single Python event loop cannot handle concurrent AI analysis requests at scale. The Spring AI client uses legacy SSE transport (`/sse`) — reconnection after failure requires application restart.
- Scaling path: Run multiple MCP server instances behind a load balancer; upgrade Java client to use Streamable HTTP transport (`/mcp`) when Spring AI supports it stably.

**No Input Size Limit on `AgentChatRequest.mensagem`:**
- Current capacity: Unbounded string accepted by the API.
- Limit: Very large messages (>50k chars) will be passed directly to GPT-4o, exhausting token budgets and incurring unexpected API costs.
- Scaling path: Add `@Size(max = 8000)` on `AgentChatRequest.mensagem` and document the limit in Swagger.

---

*Concerns audit: 2026-03-09*
