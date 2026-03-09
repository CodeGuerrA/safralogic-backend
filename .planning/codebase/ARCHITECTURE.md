# Architecture

**Analysis Date:** 2026-03-09

## Pattern Overview

**Overall:** Hexagonal Architecture (Ports & Adapters) organized as a modular monolith.

**Key Characteristics:**
- Each business domain is a self-contained module under `src/main/java/com/safralogic/backend/modules/`
- Domain entities are pure POJOs (zero framework annotations) — no JPA, no Spring in domain layer
- All infrastructure dependencies are inverted through port interfaces defined in the domain layer
- Two types of adapters: driving adapters (REST controllers) and driven adapters (persistence, external services)
- Cross-cutting concerns (security, exception handling, config) live in `shared/` and apply to all modules

## Modules

There are 7 modules, each with the same internal structure:

| Module | Purpose |
|--------|---------|
| `user` | Authentication, user management, Keycloak identity integration |
| `producer` | Agricultural producer CRUD with soft delete |
| `farm` | Farms belonging to producers, soft delete |
| `field` | Talhões (fields/plots) within farms, soft delete |
| `operation` | Agricultural operations (planting, spraying, harvesting) on fields |
| `agrilibrary` | Agricultural library entries (reference materials) |
| `ai` | Multi-agent AI orchestration with Spring AI + MCP tools |

## Layers (per module)

**API Layer:**
- Purpose: HTTP boundary — receives requests, converts to domain DTOs, converts results to responses
- Location: `src/main/java/com/safralogic/backend/modules/{module}/api/`
- Contains: `controller/`, `dto/request/`, `dto/response/`, `mapper/`
- Depends on: application layer (via Facade interface)
- Used by: HTTP clients

**Application Layer:**
- Purpose: Use-case orchestration — coordinates domain logic, calls ports
- Location: `src/main/java/com/safralogic/backend/modules/{module}/application/`
- Contains: `facade/` (entry point from controllers), `service/` (one class per use case), `validator/`, `exception/`, `orchestrator/` (user module only)
- Depends on: domain ports (never infrastructure directly)
- Used by: API controllers

**Domain Layer:**
- Purpose: Business entities, rules, and port contracts — framework-free
- Location: `src/main/java/com/safralogic/backend/modules/{module}/domain/`
- Contains: `entity/` (pure POJOs), `port/` (interfaces), `dto/` (domain-internal transfer objects), `enums/`, `service/` (pure domain logic), `util/`
- Depends on: nothing (no external dependencies)
- Used by: application layer, infrastructure adapters

**Infrastructure Layer:**
- Purpose: All technical details — JPA, external HTTP calls, messaging
- Location: `src/main/java/com/safralogic/backend/modules/{module}/infrastructure/`
- Contains: `repository/` (JPA repos + adapters + JPA entities + mappers), `adapter/` (external service adapters), `external/` (Keycloak, email, Redis), `exception/`
- Depends on: domain ports (implements them)
- Used by: none (Spring DI wires adapters to ports)

## Key Abstractions

**Ports:**
- Purpose: Interfaces defined in the domain layer that decouple use cases from technical implementations
- Pattern: Named by capability — `FarmSavePort`, `FarmFindPort`, `ProducerFindPort`, `IdentityProviderPort`, `NotificationPort`, `AgentChatPort`
- Examples: `src/main/java/com/safralogic/backend/modules/farm/domain/port/FarmSavePort.java`, `src/main/java/com/safralogic/backend/modules/user/domain/port/identity/IdentityProviderPort.java`

**Facade:**
- Purpose: Single entry point from API into the application layer; shields controllers from multiple services
- Pattern: Interface + Impl in `application/facade/`; Impl delegates to individual use-case services
- Examples: `src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacade.java`, `src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacadeImpl.java`

**Use-Case Services:**
- Purpose: One class per operation (CreateFarmService, FindFarmService, DeleteFarmService, etc.)
- Pattern: Class named `{Verb}{Entity}Service`, single `execute()` method
- Examples: `src/main/java/com/safralogic/backend/modules/farm/application/service/CreateFarmService.java`

**JPA Entities (separate from domain entities):**
- Purpose: Infrastructure-only representation of database tables, annotated with JPA/Hibernate
- Pattern: Named `{Entity}JpaEntity`; uses `@SQLRestriction("active = true")` for automatic soft-delete filtering
- Examples: `src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/entity/FarmJpaEntity.java`

**Persistence Mappers:**
- Purpose: MapStruct-generated converters between domain entities and JPA entities
- Pattern: Interface named `{Entity}PersistenceMapper` with `toDomain()` and `toJpaEntity()` methods
- Examples: `src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/mapper/FarmPersistenceMapper.java`

**Persistence Adapters:**
- Purpose: Implement domain port interfaces using Spring Data JPA repositories
- Pattern: One class per write adapter, one per query adapter — `{Entity}PersistenceAdapter`, `{Entity}QueryAdapter`
- Examples: `src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/adapter/FarmPersistenceAdapter.java`

**BusinessException:**
- Purpose: Base exception for all domain/application errors, carries HTTP status and error code
- Location: `src/main/java/com/safralogic/backend/shared/exception/BusinessException.java`
- Subclasses: `{Entity}NotFoundException`, `{Entity}PersistenceException`, etc. in each module's `application/exception/` or `infrastructure/exception/`

## Data Flow

**Standard CRUD Request:**

1. HTTP request hits `{Entity}Controller` in `api/controller/`
2. Controller maps `{Entity}Request` → domain DTO using inline mapping or `{Entity}ApiMapper`
3. Controller calls `{Module}Facade.{operation}(domainRequest)`
4. Facade delegates to the matching use-case `{Verb}{Entity}Service.execute()`
5. Service calls domain ports (e.g., `FarmSavePort.save()`)
6. Port is implemented by `{Entity}PersistenceAdapter` in infrastructure
7. Adapter converts domain entity → JPA entity via MapStruct, calls `JpaRepository`
8. JPA entity returned, adapter converts back to domain entity
9. Domain entity bubbles up through facade to controller
10. Controller maps domain entity → `{Entity}Response` via `{Entity}ApiMapper`
11. Returns `ResponseEntity<{Entity}Response>`

**AI Agent Streaming Request:**

1. HTTP POST to `/v1/agent/chat` hits `AgentController`
2. Controller calls `AgentService.conversar()` → returns `Flux<String>` (SSE stream)
3. AgentService maps request to `AgentPromptDomainRequest`, calls `AgentChatPort.sendPromptStreaming()`
4. `SpringAiAgentAdapter` classifies message: CATEGORY 1/2 (simple) or CATEGORY 3 (technical)
5. CATEGORY 1/2: Supervisor LLM responds directly via streaming
6. CATEGORY 3: Java hard-codes pipeline — `AgronomicExpertWorker.executeExpertAnalysis()` (blocking, gpt-4o + 10 MCP tools) → `ReviewerAgentWorker.streamReview()` (streaming, gpt-4o-mini)
7. SSE tokens streamed back as JSON: `{"content": "...token..."}`

**User Creation Saga:**

1. `UserCreationService` validates user data
2. `SaveUserOrchestrator.execute()` coordinates the multi-step operation:
   - Creates user in Keycloak via `IdentityProviderPort`
   - Persists user in PostgreSQL via `UserSavePort`
   - Sends welcome email via `NotificationPort`
3. If PostgreSQL persist fails → rolls back Keycloak user via `UserRollbackPort`
4. Email is sent asynchronously (async thread pool, retry enabled)

**State Management:**
- All state in PostgreSQL. Soft delete via `active` boolean field with `@SQLRestriction("active = true")` on JPA entities.
- Session tokens stored in Redis (password recovery codes, refresh token tracking)
- No in-memory state — fully stateless REST API (JWT-based, `SessionCreationPolicy.STATELESS`)

## Entry Points

**REST Controllers:**
- Location: `src/main/java/com/safralogic/backend/modules/{module}/api/controller/`
- Triggers: HTTP requests
- Responsibilities: Validation (Bean Validation), request-to-domain mapping, response mapping, Swagger docs

**AgentController:**
- Location: `src/main/java/com/safralogic/backend/modules/ai/api/controller/AgentController.java`
- Triggers: `POST /v1/agent/chat`
- Responsibilities: SSE streaming endpoint, delegates to `AgentService`

**AuthController:**
- Location: `src/main/java/com/safralogic/backend/modules/user/api/controller/AuthController.java`
- Triggers: `/api/v1/auth/*`
- Responsibilities: Login, logout, token refresh, password recovery

## Error Handling

**Strategy:** All business exceptions extend `BusinessException` (abstract), which carries `errorCode`, `HttpStatus`, and `metadata`. A centralized `@RestControllerAdvice` class delegates to specialized handlers.

**Patterns:**
- `AdvancedGlobalExceptionHandler` in `shared/exception/handler/` routes exceptions to specialized handlers: `ValidationExceptionHandler`, `BusinessExceptionHandler`, `SecurityExceptionHandler`, `PersistenceExceptionHandler`, `GenericExceptionHandler`
- Responses use `AdvancedErrorResponse` DTO from `shared/exception/dto/`
- Module-specific exceptions (`FarmNotFoundException`, `ProducerNotFoundException`, etc.) extend `BusinessException` and are declared in `application/exception/` or `infrastructure/exception/`
- Infrastructure exceptions (`FarmPersistenceException`) wrap `DataAccessException` and re-throw as `BusinessException` subtypes
- AI module uses `AiIntegrationException` specifically (never `RuntimeException` directly)

## Cross-Cutting Concerns

**Security:** `shared/config/security/SecurityConfig.java` — OAuth2 JWT resource server (Keycloak JWK endpoint). `JwtAuthConverter` maps JWT roles to Spring Security authorities. `@EnableMethodSecurity` enables `@PreAuthorize` on controller methods.

**Validation:** Bean Validation (`jakarta.validation`) on request DTOs. `@Valid` enforced at controller level. Custom validators in `application/validator/` for business rules (email uniqueness, role rules, etc.).

**Logging:** SLF4J via Lombok `@Slf4j`. Structured logs with key identifiers (IDs, usernames). Facade logs at INFO for mutations, DEBUG for reads. Adapter logs wraps before/after persistence. `McpToolLoggingWrapper` audits all MCP tool calls.

**Mapping (API ↔ Domain):** Manual inline mapping in controller constructors for simple cases (e.g., `FarmController`). `FarmApiMapper` MapStruct mapper for entity → response conversions.

**Mapping (Domain ↔ JPA):** Always via MapStruct `{Entity}PersistenceMapper` interfaces, never manual field assignment in adapters.

---

*Architecture analysis: 2026-03-09*
