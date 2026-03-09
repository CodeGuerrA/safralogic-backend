# Requirements — Milestone v1.0 Security & Quality

**Version:** v1.0
**Date:** 2026-03-09
**Status:** Approved

---

## Functional Requirements

### FR-1: Authentication Enforcement

**FR-1.1** — All endpoints under `/api/v1/producers/**`, `/api/v1/farms/**`, `/api/v1/fields/**`, and `/api/v1/operations/**` must require a valid JWT Bearer token. Unauthenticated requests receive HTTP 401.

**FR-1.2** — The AI agent endpoint `/v1/agent/**` must require a valid JWT Bearer token. Unauthenticated requests receive HTTP 401.

**FR-1.3** — The agrilibrary userId must be extracted from the authenticated JWT principal server-side. The client must no longer provide `userId` as a request parameter on `findById`, `delete`, and `search` operations.

**FR-1.4** — Auth endpoints (`/api/v1/auth/login`, `/api/v1/auth/forgot-password`) must remain publicly accessible (no JWT required), but are subject to rate limiting (FR-4).

### FR-2: Bug Fixes

**FR-2.1** — `POST /api/v1/agricultural-libraries` must be reachable and create a new library item, returning HTTP 201. Previously missing `@PostMapping` annotation.

**FR-2.2** — Soft-deleting an agricultural library item must not reactivate it. The `active` field must be mapped from the domain entity, not hardcoded to `true`.

**FR-2.3** — The AI module must use the Spring-managed `ObjectMapper` bean. No ad-hoc `new ObjectMapper()` instances in `SpringAiAgentAdapter` or `McpClientConfig`.

**FR-2.4** — The user deactivation orchestrator must be named `DeactivateUserOrchestrator` (not `DesactiveUserOrchestrator`). The injection variable in `UserModuleFacadeImpl` must match.

### FR-3: Database Migrations

**FR-3.1** — Database schema changes must be managed by Flyway. The current schema must be captured in `V1__initial_schema.sql`.

**FR-3.2** — The application must use `spring.jpa.hibernate.ddl-auto=validate` in production/default configuration. Hibernate must not auto-mutate the schema.

**FR-3.3** — SQL query logging (`spring.jpa.show-sql`) must be disabled in non-development environments. Only the `dev` Spring profile enables SQL logging.

**FR-3.4** — Test environments must continue to work with H2 in-memory DB (`ddl-auto=create-drop`). Flyway must be disabled in the test profile.

### FR-4: Rate Limiting

**FR-4.1** — Auth endpoints (`/api/v1/auth/login`, `/api/v1/auth/forgot-password`) must enforce a rate limit of 10 requests per minute per IP address. Exceeding the limit returns HTTP 429 with `X-Rate-Limit-Retry-After-Seconds` header.

**FR-4.2** — The AI chat endpoint (`/v1/agent/chat`) must enforce a rate limit of 20 requests per minute per IP address. Exceeding the limit returns HTTP 429 with `X-Rate-Limit-Retry-After-Seconds` header.

**FR-4.3** — Rate limiting must be in-process (no Redis/external store required). IP address is the rate-limit key.

### FR-5: Test Coverage

**FR-5.1** — The `isSimpleConversation()` classification logic must have unit tests covering: greeting inputs (CATEGORY 1), capability/feature questions (CATEGORY 2), technical agronomic inputs (CATEGORY 3), and edge cases (empty, mixed, very long messages).

**FR-5.2** — The CATEGORY 3 agent pipeline (Expert analysis → Reviewer formatting) must have unit tests. The `AgronomicExpertWorker` and `ReviewerAgentWorker` must be testable with mocked `ChatModel`.

**FR-5.3** — The SSE streaming endpoint (`POST /v1/agent/chat`) must have an integration test that validates the response is a `text/event-stream` with `{"content": "..."}` JSON tokens.

**FR-5.4** — The `agrilibrary` module must have service-layer tests covering: create, findById, delete, search operations. At minimum happy-path and not-found cases.

**FR-5.5** — `SaveUserOrchestrator` must have tests covering: success path (Keycloak + DB + email all succeed), rollback on `UserPersistenceException` (Keycloak user is deleted), and no rollback on email failure (user exists in DB but email silently fails).

---

## Non-Functional Requirements

### NFR-1: Security
- All business data endpoints protected by JWT by default — no endpoint should be inadvertently open
- No client-supplied `userId` trusted for ownership decisions

### NFR-2: Reliability
- Schema managed via migration files — no implicit schema mutations at startup
- Rate limiting active to prevent OpenAI cost abuse

### NFR-3: Maintainability
- Naming typos corrected before further development accrues on misspelled classes
- Single `ObjectMapper` bean to avoid divergent serialization behavior
- Tests protect the core AI routing logic from regressions

### NFR-4: Test Isolation
- Tests must not require external services (Keycloak, PostgreSQL, MCP, OpenAI) — all external dependencies mocked

---

## Acceptance Criteria

| ID | Requirement | Acceptance Criteria |
|----|-------------|---------------------|
| AC-1.1 | Auth enforcement — business endpoints | `curl -X GET /api/v1/producers` without JWT → 401 |
| AC-1.2 | Auth enforcement — AI endpoint | `curl -X POST /v1/agent/chat` without JWT → 401 |
| AC-1.3 | IDOR fix — agrilibrary | No `userId` in agrilibrary request params; controller reads from JWT |
| AC-2.1 | Agrilibrary create | `POST /api/v1/agricultural-libraries` with valid body → 201 |
| AC-2.2 | Soft-delete safe | Updating an agrilibrary item does not flip `active=true` |
| AC-2.3 | ObjectMapper | No `new ObjectMapper()` in `SpringAiAgentAdapter` or `McpClientConfig` |
| AC-2.4 | Typo fix | `DeactivateUserOrchestrator` class and reference in `UserModuleFacadeImpl` |
| AC-3.1 | Flyway active | `V1__initial_schema.sql` exists; app starts without `ddl-auto=update` |
| AC-3.2 | ddl-auto=validate | Default profile uses `validate`; no Hibernate schema changes on start |
| AC-3.3 | show-sql dev-only | `application.properties` has `show-sql=false`; `application-dev.properties` has `show-sql=true` |
| AC-4.1 | Auth rate limiting | 11th login attempt within 1 min from same IP → 429 |
| AC-4.2 | AI rate limiting | 21st AI chat within 1 min from same IP → 429 |
| AC-5.1 | isSimpleConversation tests | All 4 input categories covered + edge cases; all tests green |
| AC-5.2 | Pipeline tests | Expert + Reviewer unit tests with mocked ChatModel; all green |
| AC-5.3 | SSE endpoint test | Integration test validates `text/event-stream` content-type and JSON token format |
| AC-5.4 | Agrilibrary tests | Service tests for create/findById/delete/search; happy-path + not-found |
| AC-5.5 | Orchestrator tests | SaveUserOrchestrator: success + rollback + email-failure paths |

---

## Out of Scope

- New features, modules, or business capabilities
- Spring AI upgrade to GA
- Role-based authorization beyond `authenticated()` (that's a future milestone)
- Distributed rate limiting (no Redis for rate limiting this milestone)
- MCP server scaling / redundancy
- Frontend or mobile concerns
