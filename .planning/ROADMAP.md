# Roadmap — SafraLogic Backend

## Milestone v1.0 — Security & Quality

**Goal:** Secure the API, fix known bugs, introduce database migration management, and add test coverage to the core product (AI module) and critical paths.

**Start:** 2026-03-09
**Phases:** 5

---

## Phase 1 — Security Enforcement & Rate Limiting

**Scope:** Fix the most critical production vulnerability (all business endpoints are public) and protect against brute-force and cost-abuse attacks.

**Why first:** Zero-risk dependencies. All changes are in `SecurityConfig.java` + agrilibrary controller. Test suites will need `@WithMockUser` adjustments but that's a known, contained fix.

**Requirements addressed:** FR-1.1, FR-1.2, FR-1.3, FR-1.4, FR-4.1, FR-4.2, FR-4.3

**Deliverables:**
- `SecurityConfig.java` — `permitAll()` replaced with `authenticated()` for producers, farms, fields, operations, and AI agent endpoints
- `AgriculturalLibraryController.java` — `userId` extracted from JWT `Authentication.getName()`, `@RequestParam userId` removed
- `RateLimitingFilter.java` (new) — `jakarta.servlet.Filter` using Bucket4j, IP-keyed, 10 req/min auth, 20 req/min AI
- `pom.xml` — `bucket4j-core` dependency added
- Existing `@WebMvcTest` tests updated with `@WithMockUser` where broken by auth change
- Manual smoke test: unauthenticated request to `/api/v1/producers` → 401

**UAT:**
- [ ] Unauthenticated `GET /api/v1/producers` → 401
- [ ] Unauthenticated `POST /v1/agent/chat` → 401
- [ ] Authenticated request to same endpoints → 200/204
- [ ] agrilibrary controller no longer has `userId` as `@RequestParam`
- [ ] 11th login attempt from same IP within 1 min → 429 with `X-Rate-Limit-Retry-After-Seconds`
- [ ] 21st AI chat from same IP within 1 min → 429

---

## Phase 2 — Bug Fixes

**Scope:** Fix 4 known bugs that have been in the codebase since initial development. All isolated, low-risk changes.

**Why second:** Independent of tests (Phase 4-5). Fixing the agrilibrary create bug before writing tests (Phase 5) ensures tests cover working code.

**Requirements addressed:** FR-2.1, FR-2.2, FR-2.3, FR-2.4

**Deliverables:**
- `AgriculturalLibraryController.java` — `@PostMapping` + `@ResponseStatus(HttpStatus.CREATED)` added to `create()`
- `AgriculturalLibraryPersistenceAdapter.java` — `active` field mapped from domain entity (not hardcoded `true`)
- `SpringAiAgentAdapter.java` — `ObjectMapper` injected via constructor (remove `new ObjectMapper()`)
- `McpClientConfig.java` — `ObjectMapper` injected via constructor (remove `new ObjectMapper()`)
- `DesactiveUserOrchestrator.java` renamed to `DeactivateUserOrchestrator.java`
- `UserModuleFacadeImpl.java` — injection reference updated to `deactivateUserOrchestrator`

**UAT:**
- [ ] `POST /api/v1/agricultural-libraries` with valid body → 201 (not 404/405)
- [ ] Update existing library item → `active` field preserved (not reset to `true`)
- [ ] No `new ObjectMapper()` in `SpringAiAgentAdapter` or `McpClientConfig` (grep check)
- [ ] `DeactivateUserOrchestrator` exists; no `DesactiveUserOrchestrator` in codebase

---

## Phase 3 — Database Migrations & Production Config

**Scope:** Introduce Flyway to manage schema history. Switch from dangerous `ddl-auto=update` to `validate`. Move `show-sql` to dev-only profile.

**Why third:** Independent of security and bugs. Must be done before the project grows (adding more entities later without migrations is increasingly risky). Test profile approach confirmed by research.

**Requirements addressed:** FR-3.1, FR-3.2, FR-3.3, FR-3.4

**Deliverables:**
- `pom.xml` — `flyway-core` + `flyway-database-postgresql` dependencies added
- `src/main/resources/db/migration/V1__initial_schema.sql` — complete schema for all 7 modules (users, producers, farms, fields, operations, agricultural_libraries, + any session/Redis-mapped tables)
- `application.properties` — `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.show-sql=false`, `spring.flyway.baseline-on-migrate=true`
- `application-dev.properties` (new) — `spring.jpa.show-sql=true`, `spring.jpa.properties.hibernate.format_sql=true`
- `application-test.properties` — `spring.flyway.enabled=false`, `spring.jpa.hibernate.ddl-auto=create-drop`

**UAT:**
- [ ] App starts successfully with Flyway enabled (no "schema dirty" error)
- [ ] `flyway_schema_history` table exists in PostgreSQL after startup
- [ ] `application.properties` has `ddl-auto=validate` (not `update`)
- [ ] `show-sql=true` only in `application-dev.properties`
- [ ] All existing tests still pass with H2 + `flyway.enabled=false`

---

## Phase 4 — Test Coverage: AI Module

**Scope:** The AI module is the core product differentiator and has zero test coverage. Add focused unit and integration tests for the routing logic, agent pipeline, and SSE streaming endpoint.

**Why fourth:** Depends on Phase 2 (ObjectMapper fix makes adapter injectable/testable). Most complex phase — needs isolated focus.

**Requirements addressed:** FR-5.1, FR-5.2, FR-5.3

**Deliverables:**
- `SpringAiAgentAdapterTest.java` — unit tests for `isSimpleConversation()`:
  - CATEGORY 1: greeting inputs (e.g., "boa tarde", "olá")
  - CATEGORY 2: capability questions (e.g., "o que você sabe fazer?")
  - CATEGORY 3: technical inputs (e.g., "calagem de soja", "análise de solo")
  - Edge cases: empty string, very long message, mixed greeting + technical term
- `AgronomicExpertWorkerTest.java` — unit tests with mocked `ChatModel`:
  - Happy-path: valid MCP tool response → structured METADATA BLOCK
  - `acao_requerida` flow: `dado_usuario_obrigatorio` triggers DADOS_NECESSARIOS block
- `ReviewerAgentWorkerTest.java` — unit tests with mocked `ChatModel`:
  - `streamReview()` returns `Flux<String>` with expected token format
- `AgentControllerTest.java` — Spring MVC integration test:
  - `POST /v1/agent/chat` with valid JWT and body → `text/event-stream` response
  - Validates `{"content": "..."}` JSON token format in stream

**UAT:**
- [ ] All AI module tests green (`mvn test -pl . -Dtest="**/ai/**"`)
- [ ] `isSimpleConversation()` covered for all 3 categories + edge cases
- [ ] Expert and Reviewer workers testable without real OpenAI calls
- [ ] SSE endpoint test validates stream content-type and token format

---

## Phase 5 — Test Coverage: Agrilibrary & Orchestrator

**Scope:** Cover the agrilibrary module (zero tests, known bugs now fixed) and the critical `SaveUserOrchestrator` rollback behavior.

**Why fifth:** Depends on Phase 2 (agrilibrary bugs fixed — tests must cover correct code). Last phase — clean up remaining coverage gaps.

**Requirements addressed:** FR-5.4, FR-5.5

**Deliverables:**
- `CreateAgriculturalLibraryServiceTest.java` — unit tests: success path, persistence exception
- `FindAgriculturalLibraryServiceTest.java` — unit tests: found, not-found (throws `AgriculturalLibraryNotFoundException`)
- `DeleteAgriculturalLibraryServiceTest.java` — unit tests: success, not-found
- `AgriculturalLibraryControllerTest.java` — `@WebMvcTest` tests:
  - `POST` → 201 (with `@WithMockUser`)
  - `GET /{id}` → 200
  - `DELETE /{id}` → 204
  - `userId` not in request params
- `SaveUserOrchestratorTest.java` — unit tests:
  - Success: Keycloak created, DB persisted, email sent
  - Rollback: DB throws `UserPersistenceException` → `userRollbackPort.performRollback()` called
  - Email failure: unchecked exception from email → rollback NOT called, user exists in DB
  - Fixture: `UserFixture` reused for test data

**UAT:**
- [ ] All agrilibrary tests green
- [ ] All `SaveUserOrchestratorTest` cases pass
- [ ] `mvn test` full suite green (no regressions)

---

## Summary

| Phase | Name | Key Risk | Est. Complexity |
|-------|------|----------|-----------------|
| 1 | Security Enforcement & Rate Limiting | Breaks existing tests (auth) | Medium |
| 2 | Bug Fixes | Low — isolated changes | Low |
| 3 | Database Migrations & Config | Initial SQL must match exact schema | Medium |
| 4 | Test Coverage: AI Module | Spring AI mocking complexity | High |
| 5 | Test Coverage: Agrilibrary & Orchestrator | None — straightforward JUnit | Medium |

**Next step:** `/gsd:plan-phase 1` to create the detailed execution plan for Phase 1.
