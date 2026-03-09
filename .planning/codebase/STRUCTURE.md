# Codebase Structure

**Analysis Date:** 2026-03-09

## Directory Layout

```
safra-logic-backend/
├── src/
│   ├── main/
│   │   ├── java/com/safralogic/backend/
│   │   │   ├── modules/                    # Business domain modules
│   │   │   │   ├── user/                   # Users, auth, Keycloak, Redis, email
│   │   │   │   ├── producer/               # Agricultural producers
│   │   │   │   ├── farm/                   # Farms (belong to producers)
│   │   │   │   ├── field/                  # Talhões/plots (belong to farms)
│   │   │   │   ├── operation/              # Agricultural operations on fields
│   │   │   │   ├── agrilibrary/            # Agricultural reference library
│   │   │   │   └── ai/                     # AI agent module (Spring AI + MCP)
│   │   │   └── shared/                     # Cross-cutting concerns
│   │   │       ├── config/                 # App-wide Spring config beans
│   │   │       │   ├── bean/               # Domain service config
│   │   │       │   ├── keycloak/           # Keycloak client config
│   │   │       │   ├── security/           # SecurityConfig, JwtAuthConverter
│   │   │       │   └── web/                # OpenAPI/Swagger, RestTemplate
│   │   │       ├── exception/              # Shared exception infrastructure
│   │   │       │   ├── BusinessException.java  # Abstract base exception
│   │   │       │   ├── dto/                # AdvancedErrorResponse
│   │   │       │   └── handler/            # @RestControllerAdvice handlers
│   │   │       └── util/                   # StringSanitizer
│   │   └── resources/
│   │       ├── application.properties      # All app config (env-var backed)
│   │       ├── messages.properties         # i18n error messages
│   │       └── templates/email/            # Thymeleaf HTML email templates
│   └── test/
│       └── java/com/safralogic/backend/
│           └── modules/                    # Tests mirror main module structure
│               ├── farm/
│               ├── field/
│               ├── operation/
│               ├── producer/
│               └── user/
├── pom.xml                                 # Maven build, deps, MapStruct processor
├── docker-compose.yml                      # PostgreSQL, Keycloak, Redis containers
├── Dockerfile                              # App container build
├── .planning/                              # GSD planning state
└── docs/                                   # Additional docs
```

## Module Internal Structure

Every module follows the same 4-layer layout (use `farm` as reference):

```
modules/{module}/
├── api/
│   ├── controller/         # @RestController — HTTP boundary
│   ├── dto/
│   │   ├── request/        # Incoming HTTP payloads (Bean Validation)
│   │   └── response/       # Outgoing HTTP responses
│   ├── mapper/             # MapStruct API mappers (domain → response)
│   └── validator/          # API-level validators (producer module only)
├── application/
│   ├── facade/             # {Module}Facade interface + {Module}FacadeImpl
│   ├── service/            # One class per use case: {Verb}{Entity}Service
│   ├── orchestrator/       # Multi-step sagas (user module only)
│   ├── validator/          # Business rule validators
│   └── exception/          # Module-specific BusinessException subclasses
├── domain/
│   ├── entity/             # Pure POJO domain entities
│   ├── port/               # Interfaces (contracts) for infrastructure
│   ├── dto/                # Domain-internal transfer objects
│   ├── enums/              # Domain enumerations + error codes
│   ├── service/            # Pure domain logic (user module only)
│   └── util/               # Domain utilities (user module only)
└── infrastructure/
    ├── repository/
    │   ├── {Entity}Repository.java      # Spring Data JPA interface
    │   ├── entity/                      # JPA-annotated entities ({Entity}JpaEntity)
    │   ├── adapter/                     # Port implementations using JPA
    │   └── mapper/                      # MapStruct persistence mappers
    ├── adapter/             # Non-JPA adapters (AI, operations)
    ├── external/            # External service integrations (user module)
    │   ├── keycloak/        # Keycloak admin + auth client
    │   ├── email/           # SMTP + Thymeleaf email
    │   └── redis/           # Redis adapter for recovery codes
    └── exception/           # Infrastructure-level exceptions
```

## Key File Locations

**Application Entry Point:**
- Main class: Search for `@SpringBootApplication` — likely `src/main/java/com/safralogic/backend/SafralogicBackendApplication.java`

**Security Configuration:**
- `src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java` — JWT + CORS + route permissions
- `src/main/java/com/safralogic/backend/shared/config/security/JwtAuthConverter.java` — role extraction from JWT

**Global Exception Handling:**
- `src/main/java/com/safralogic/backend/shared/exception/handler/AdvancedGlobalExceptionHandler.java` — routes to specialized handlers
- `src/main/java/com/safralogic/backend/shared/exception/BusinessException.java` — base exception

**AI Module Key Files:**
- `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java` — Supervisor/Orchestrator (message classification + pipeline dispatch)
- `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java` — MCP tool caller (gpt-4o)
- `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/ReviewerAgentWorker.java` — Formatter/Reviewer (gpt-4o-mini, streaming)
- `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpClientConfig.java` — MCP SSE client config
- `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/functions/AgentRoutingFunctions.java` — `callAgronomicExpert` / `callReviewerAgent` Function beans

**User Module Key Files:**
- `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/SaveUserOrchestrator.java` — user creation saga (Keycloak + DB + email with rollback)
- `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/keycloak/` — full Keycloak admin client integration
- `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/email/` — async SMTP email with Thymeleaf templates + retry

**Application Configuration:**
- `src/main/resources/application.properties` — all properties, all backed by environment variables
- `src/main/resources/messages.properties` — i18n messages for exception responses
- `src/main/resources/templates/email/` — Thymeleaf HTML templates for emails
- `docker-compose.yml` — PostgreSQL, Keycloak, Redis service definitions

**Test Fixtures:**
- `src/test/java/com/safralogic/backend/modules/{module}/fixture/` — test data factories

## Naming Conventions

**Files:**
- Domain entities: `{Entity}.java` (e.g., `Farm.java`, `Producer.java`)
- JPA entities: `{Entity}JpaEntity.java` (e.g., `FarmJpaEntity.java`)
- Ports: `{Entity}{Capability}Port.java` (e.g., `FarmSavePort.java`, `FarmFindPort.java`)
- Services: `{Verb}{Entity}Service.java` (e.g., `CreateFarmService.java`, `DeleteFarmService.java`)
- Facade interface: `{Module}Facade.java` (e.g., `FarmModuleFacade.java`)
- Facade implementation: `{Module}FacadeImpl.java` (e.g., `FarmModuleFacadeImpl.java`)
- Persistence adapter: `{Entity}PersistenceAdapter.java` (write operations)
- Query adapter: `{Entity}QueryAdapter.java` (read operations)
- Persistence mapper: `{Entity}PersistenceMapper.java`
- API mapper: `{Entity}ApiMapper.java`
- API request DTOs: `Create{Entity}Request.java`, `Update{Entity}Request.java`
- API response DTOs: `{Entity}Response.java`
- Domain DTOs: `Create{Entity}DomainRequest.java`, `Update{Entity}DomainRequest.java`
- Exceptions: `{Entity}NotFoundException.java`, `{Entity}PersistenceException.java`
- Error code enums: `{Entity}ErrorCode.java` (or `{Module}ErrorCode.java`)

**Directories:**
- Module names: lowercase, single word (`farm`, `field`, `user`, `producer`, `operation`, `agrilibrary`, `ai`)
- Sub-packages: lowercase (`api`, `application`, `domain`, `infrastructure`, `repository`, `adapter`, `mapper`)

## Where to Add New Code

**New Business Module (e.g., `harvest`):**
1. Create: `src/main/java/com/safralogic/backend/modules/harvest/`
2. Follow the 4-layer structure of an existing module (use `farm` as template)
3. Domain entity: `domain/entity/Harvest.java` — pure POJO with business methods
4. Ports: `domain/port/HarvestSavePort.java`, `domain/port/HarvestFindPort.java`, etc.
5. JPA entity: `infrastructure/repository/entity/HarvestJpaEntity.java` — add `@SQLRestriction("active = true")` if soft delete needed
6. Add FK index: `@Index(name = "idx_harvests_{fk_column}", columnList = "{fk_column}")` on `@Table`
7. Persistence adapter: `infrastructure/repository/adapter/HarvestPersistenceAdapter.java`
8. Services: `application/service/CreateHarvestService.java`, etc.
9. Facade: `application/facade/HarvestModuleFacade.java` + `HarvestModuleFacadeImpl.java`
10. Controller: `api/controller/HarvestController.java` at `/api/v1/harvests`
11. Tests: `src/test/java/com/safralogic/backend/modules/harvest/` (mirror structure)

**New Use Case in Existing Module:**
1. New port if infrastructure interaction changes: `domain/port/`
2. New service: `application/service/{Verb}{Entity}Service.java` with single `execute()` method
3. Add method to facade interface and implement in FacadeImpl
4. Add controller endpoint (new HTTP method or path)
5. Add test: `src/test/java/.../{module}/application/service/`

**New External Integration:**
1. Define port interface in `domain/port/` (e.g., `SmsNotificationPort.java`)
2. Create adapter in `infrastructure/external/{service}/adapter/`
3. Config properties class in `infrastructure/external/{service}/config/`
4. Wire in `shared/config/` or module config if needed

**New Exception Type:**
1. Extend `BusinessException` from `shared/exception/`
2. Place in `modules/{module}/application/exception/` for domain/application errors
3. Place in `modules/{module}/infrastructure/exception/` for infra errors
4. Use module-specific error code enum from `domain/enums/{Module}ErrorCode.java`

**New AI Tool / MCP Extension:**
1. New MCP tools are added to the Python MCP server (`/home/carlos-garcia/Documentos/mcp_agronomia/`)
2. Spring AI picks them up automatically via `McpClientConfig` and `SyncMcpToolCallbackProvider`
3. Update `AgronomicExpertWorker` system prompt to document the new tool
4. No Java code changes required for new MCP tools

**Shared Utilities:**
- Cross-module utilities: `src/main/java/com/safralogic/backend/shared/util/`
- Domain-level utilities (module-specific): `src/main/java/com/safralogic/backend/modules/{module}/domain/util/`

## Special Directories

**`.planning/`:**
- Purpose: GSD workflow state, planning documents, phase tracking
- Generated: No (maintained by GSD commands)
- Committed: Yes

**`target/`:**
- Purpose: Maven build output, compiled classes, generated MapStruct implementations
- Generated: Yes (by `mvn compile`)
- Committed: No

**`src/main/resources/templates/email/`:**
- Purpose: Thymeleaf HTML email templates rendered by `EmailTemplateProcessor`
- Key files: `welcome-email.html`, `recovery-code.html`
- Committed: Yes

**`.agent/`, `.claude/`:**
- Purpose: Agent/AI workflow scripts and skills
- Committed: Yes

---

*Structure analysis: 2026-03-09*
