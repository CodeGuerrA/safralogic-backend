# Research Summary — Milestone v1.0 Security & Quality

*2026-03-09 — Synthesized from Context7 + codebase analysis*

---

## Stack Additions Needed

### Flyway (database migrations)
- **Dependency:** `org.flywaydb:flyway-core` (Spring Boot manages version via BOM)
- **Additional:** `org.flywaydb:flyway-database-postgresql` (Spring Boot 3.x requires explicit dialect)
- **H2 tests:** `spring.flyway.enabled=false` in `application-test.properties` (H2 uses DDL-auto=create-drop for tests)
- **Script location:** `src/main/resources/db/migration/V{n}__{description}.sql`
- **Spring Boot auto-config:** Just adding `flyway-core` triggers autoconfiguration — Flyway runs before Hibernate at startup
- **`baselineOnMigrate=true`** required when adding Flyway to an existing populated DB (avoids "schema already exists" failure)
- **Switch:** `spring.jpa.hibernate.ddl-auto=validate` in production, `create-drop` in test profile

### Bucket4j (rate limiting)
- **Dependency:** `io.github.bucket4j:bucket4j-core` (no distributed backend needed — in-process)
- **Pattern:** `jakarta.servlet.Filter` (Spring Boot 3.x uses jakarta namespace, NOT javax)
- **Per-IP keying:** Use `request.getRemoteAddr()` as bucket key → `ConcurrentHashMap<String, Bucket>`
- **Limits:**
  - Auth endpoints (login, forgot-password): 10 req/min per IP
  - AI chat: 20 req/min per IP (OpenAI cost protection)
- **Response:** HTTP 429 with `X-Rate-Limit-Retry-After-Seconds` header
- **Registration:** `@Component` filter with `@Order` low enough to run before security chain, OR registered explicitly in `SecurityConfig`

### Spring AI Testing
- **ChatClient mock:** Use `@MockBean ChatModel chatModel` — `ChatClient` is built from `ChatModel`, so mock the model
- **Streaming tests:** `StepVerifier` from `io.projectreactor:reactor-test` (already transitive via WebFlux)
- **SSE endpoint:** `WebTestClient` with `.get().uri(...).accept(MediaType.TEXT_EVENT_STREAM)`
- **`isSimpleConversation()` testing:** Method is private in `SpringAiAgentAdapter` → extract to package-private or use `ReflectionTestUtils`

---

## Architecture Integration Points

### Security enforcement (Phase 1)
- **File:** `shared/config/security/SecurityConfig.java`
- **Change:** Replace `permitAll()` with `authenticated()` for all 4 business module routes
- **File:** `agrilibrary/api/controller/AgriculturalLibraryController.java`
- **Change:** Extract `userId` from `Authentication.getName()` instead of `@RequestParam`
- **Impact on tests:** Existing `@WebMvcTest` tests that call these endpoints will break — need `@WithMockUser` or mock JWT security context

### Bug fixes (Phase 2)
- **Agrilibrary @PostMapping:** Add `@PostMapping` + `@ResponseStatus(HttpStatus.CREATED)` to `create()` method
- **Active hardcode:** Fix `toJpaEntity()` in `AgriculturalLibraryPersistenceAdapter` to map `active` from domain entity
- **ObjectMapper:** Inject `ObjectMapper` bean via constructor in `SpringAiAgentAdapter` + `McpClientConfig`
- **Typo:** Rename `DesactiveUserOrchestrator` → `DeactivateUserOrchestrator`, update `UserModuleFacadeImpl`

### Flyway (Phase 3)
- **Initial migration:** One `V1__initial_schema.sql` covering all 7 modules (single PostgreSQL schema)
- **Generation approach:** Extract DDL from existing JPA entities — look at `@Table`, `@Column`, FK relationships, indexes
- **Test profile:** `application-test.properties` → `spring.flyway.enabled=false`, `spring.jpa.hibernate.ddl-auto=create-drop`
- **Production:** `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.show-sql=false`
- **Dev profile:** `application-dev.properties` → `spring.jpa.show-sql=true`

### Rate limiting (Phase 4 — bundled with tests or Phase 2)
- **Placement:** New `RateLimitingFilter` in `shared/config/security/` or `shared/filter/`
- **URL matching:** `/api/v1/auth/login`, `/api/v1/auth/forgot-password`, `/v1/agent/chat`
- **No session needed:** Key by IP, stored in `ConcurrentHashMap`

---

## Pitfalls to Avoid

| Pitfall | Prevention |
|---------|------------|
| `baselineOnMigrate=false` on existing DB → Flyway throws "schema dirty" | Set `spring.flyway.baseline-on-migrate=true` on first run |
| Initial SQL mismatches JPA entities → `ddl-auto=validate` fails at startup | Test validate mode in staging before switching prod |
| Tests break when auth added to routes | Add `@WithMockUser` in `@WebMvcTest` tests; add `spring-security-test` where missing |
| H2 doesn't support all PostgreSQL DDL (e.g., `@SQLRestriction`) | Keep H2 tests with `ddl-auto=create-drop` + `flyway.enabled=false` |
| Bucket4j uses `javax.servlet` (old) — Spring Boot 3 uses `jakarta.servlet` | Use `bucket4j-core` only, implement filter with `jakarta.servlet.Filter` |
| Spring AI `ChatClient` hard to mock (builder pattern) | Mock `ChatModel` bean, not `ChatClient`; use `@MockBean ChatModel` |
| `isSimpleConversation()` is private — can't unit test directly | Extract to package-private method or use `ReflectionTestUtils.invokeMethod()` |
| Rate limiter uses session (stateless API) | Key on IP address, not session |

---

## Build Order Recommendation

1. **Phase 1: Security** — SecurityConfig + IDOR fix (highest security risk, no test dependencies)
2. **Phase 2: Bug fixes** — All broken/incorrect code (unblocks agrilibrary tests in Phase 4)
3. **Phase 3: Flyway + prod config** — Migrations + ddl-auto=validate (independent of tests)
4. **Phase 4: Test coverage** — AI module + agrilibrary + SaveUserOrchestrator (needs bugs fixed first)
5. **Phase 5: Rate limiting** — Bucket4j filter (needs security enforcement in place first)

*Note: Phase 5 can merge into Phase 1 or Phase 2 if team prefers fewer phases.*
