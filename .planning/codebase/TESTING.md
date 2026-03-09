# Testing Patterns

**Analysis Date:** 2026-03-09

## Test Framework

**Runner:**
- JUnit 5 (JUnit Jupiter) — provided via `spring-boot-starter-test`
- Config: no explicit `surefire` config in `pom.xml` — uses Maven defaults

**Assertion Libraries:**
- JUnit Assertions: `org.junit.jupiter.api.Assertions.*` — used in most test files
- AssertJ: `org.assertj.core.api.Assertions.assertThat(...)` — used in some field module tests (inconsistent)
- No preference enforced — both are present in the codebase

**Mocking Framework:**
- Mockito via `spring-boot-starter-test` — `@ExtendWith(MockitoExtension.class)` for unit tests
- `@Mock` + `@InjectMocks` pattern throughout
- No PowerMock or other mocking framework

**Run Commands:**
```bash
./mvnw test               # Run all tests
./mvnw test -Dtest=ClassName  # Run single test class
./mvnw verify             # Run tests + verify phase
```

## Test File Organization

**Location:**
- Separate source tree: `src/test/java/`
- Mirror package structure of main: `com.safralogic.backend.modules.{module}.{layer}`

**Naming:**
- Test classes: `{ClassName}Test.java` — e.g. `CreateProducerServiceTest.java`
- Integration test classes: `{ClassName}IntegrationTest.java` — e.g. `UserInfrastructureIntegrationTest.java`
- Fixture classes: `{Module}Fixture.java` — e.g. `ProducerFixture.java`, `FarmFixture.java`

**Structure within test source tree:**
```
src/test/java/com/safralogic/backend/modules/
├── producer/
│   ├── application/
│   │   ├── service/         # Unit tests for each service
│   │   └── facade/          # Unit tests for facade orchestration
│   ├── domain/
│   │   └── entity/          # Unit tests for domain entity behavior
│   ├── infrastructure/
│   │   └── repository/
│   │       └── adapter/     # Integration tests with H2
│   ├── api/
│   │   └── controller/      # Unit tests for controller layer
│   └── fixture/             # Shared fixture factory
├── farm/                    # Same structure as producer
├── field/                   # Same structure
├── user/                    # Same structure
└── operation/               # Same structure
```

## Test Structure

**Suite Organization:**
```java
@ExtendWith(MockitoExtension.class)   // Unit tests
class CreateProducerServiceTest {

    @Mock
    private ProducerSavePort savePort;

    @InjectMocks
    private CreateProducerService createProducerService;

    @Test
    @DisplayName("Deve criar um produtor com sucesso quando os dados forem validos")
    void should_create_producer_when_valid_data() {
        // Arrange
        // Act
        // Assert
    }
}
```

**Patterns:**
- **AAA pattern strictly enforced:** every test is divided into `// Arrange`, `// Act`, `// Assert` comments
- `@DisplayName` on each test — written in pt-BR, in human-readable sentence form
- Test method names in snake_case with `should_` prefix: `should_create_producer_when_valid_data()`, `should_throw_producer_not_found_when_producer_is_inactive()`
- No `@BeforeEach` in unit tests — setup done inline per test
- `@BeforeEach` used in persistence integration tests to set up prerequisite data (e.g., persisting a producer before testing farm)

**Exception in field module:** Some tests there omit `@DisplayName` and the `// Arrange / // Act / // Assert` comments, indicating the pattern is newer than some tests. Newer tests consistently follow the full pattern.

## Mocking

**Framework:** Mockito

**Unit test pattern:**
```java
@ExtendWith(MockitoExtension.class)
class CreateFarmServiceTest {

    @Mock
    private FarmSavePort savePort;

    @Mock
    private ProducerFindPort producerFindPort;

    @InjectMocks
    private CreateFarmService createFarmService;

    @Test
    void should_create_farm_when_producer_is_active() {
        when(producerFindPort.findById(request.producerId())).thenReturn(Optional.of(producer));
        when(savePort.save(any(Farm.class))).thenReturn(expectedFarm);

        Farm result = createFarmService.execute(request);

        verify(producerFindPort, times(1)).findById(request.producerId());
        verify(savePort, times(1)).save(any(Farm.class));
    }
}
```

**Common Mockito imports used:**
```java
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
```

**What to mock:**
- All ports (output ports): `ProducerSavePort`, `ProducerFindPort`, `FarmSavePort`, etc.
- Cross-module facades when called from a service: `FarmModuleFacade`, `ProducerModuleFacade`
- Infrastructure services: `StringSanitizer`, `NameNormalizer`, `UserEmailValidator`
- Application services when testing the facade: mock each individual service

**What NOT to mock:**
- Domain entities — construct them directly via builders or fixture factories
- MapStruct mapper implementations — use real implementations in integration tests (`@Import({ MapperImpl.class })`)

**Verify pattern:**
- Always verify the critical port/service was called: `verify(savePort, times(1)).save(any(Farm.class))`
- Verify negative cases with `never()`: `verify(savePort, never()).save(any())` when precondition fails

## Fixtures and Factories

**Pattern:** Static factory class per module — `final` class with private constructor

```java
// src/test/java/com/safralogic/backend/.../fixture/ProducerFixture.java
public final class ProducerFixture {

    private ProducerFixture() {}

    public static Producer validProducer() { ... }           // No ID (for persistence tests)
    public static Producer validProducerWithId() { ... }     // With ID (for mock returns)
    public static ProducerJpaEntity validJpaEntity() { ... } // For JPA-layer tests
    public static CreateProducerDomainRequest validCreateDomainRequest() { ... }
    public static UpdateProducerDomainRequest validUpdateDomainRequest() { ... }
    public static CreateProducerRequest validCreateRequest() { ... }  // API-layer request
    public static UpdateProducerRequest validUpdateRequest() { ... }
    public static ProducerResponse validResponse() { ... }
}
```

**Method naming convention in fixtures:**
- `valid{Type}()` — without ID, for persistence tests
- `valid{Type}WithId()` — with ID set to `1L`, for mock return values
- `valid{Layer}Request()` — API-layer request DTOs
- `valid{Layer}DomainRequest()` — domain-layer request records
- `valid{Type}Response()` — API response DTOs

**Fixture location:**
- `src/test/java/com/safralogic/backend/modules/{module}/fixture/{Module}Fixture.java`
- One fixture class per module — shared across all test layers in that module

**Cross-module fixture usage:**
- Integration tests import fixtures from other modules: `FarmPersistenceAdapterTest` imports `ProducerFixture` to set up prerequisite producer data

## Coverage

**Requirements:** No explicit coverage target enforced in `pom.xml` (no JaCoCo plugin configured)

**View Coverage:**
```bash
./mvnw test jacoco:report   # After adding JaCoCo plugin
```

## Test Types

**Unit Tests:**
- Scope: single class, all dependencies mocked
- Annotation: `@ExtendWith(MockitoExtension.class)`
- Covers: services, facades, controllers, domain entities
- Files: `*ServiceTest.java`, `*FacadeImplTest.java`, `*ControllerTest.java`, `*Test.java` (entity)
- Typical assertions: verify output values, verify port/service was called `times(N)`, assert exceptions thrown

**Integration Tests (Persistence layer):**
- Scope: adapter + JPA repository + H2 in-memory database
- Annotation: `@DataJpaTest` + `@Import({ AdapterClass.class, MapperImpl.class })`
- H2 used as in-memory substitute for PostgreSQL
- `TestEntityManager` used when explicit flush/clear is needed for cache invalidation
- Tests cover: save, findById, findAll (paginated), soft delete via `@SQLRestriction`
- Files: `*PersistenceAdapterTest.java`, `*InfrastructureIntegrationTest.java`
- Example imports pattern:
  ```java
  @DataJpaTest
  @Import({ ProducerPersistenceAdapter.class, ProducerQueryAdapter.class,
            ProducerPersistenceMapperImpl.class })
  class ProducerPersistenceAdapterTest { ... }
  ```

**E2E / Full context tests:** Not present in codebase.

## Common Patterns

**Async Testing:**
Not applicable — no async test patterns observed. `@DataJpaTest` tests use `entityManager.flush()` + `entityManager.clear()` to simulate transaction boundaries:
```java
persistenceAdapter.save(user);
entityManager.flush();
entityManager.clear();
Optional<User> found = queryAdapter.findByKeycloakId(user.getKeycloakId());
```

**Error / Exception Testing:**
```java
// Pattern 1: assertThrows (JUnit 5 — most common)
assertThrows(ProducerNotFoundException.class, () -> createFarmService.execute(request));
verify(savePort, never()).save(any(Farm.class));

// Pattern 2: assertThrows with typed exception (where cause must be verified)
FarmNotFoundException ex = assertThrows(FarmNotFoundException.class, () -> service.execute(request));
```

**Soft delete testing (integration):**
```java
// Arrange: save, then deactivate
Farm saved = persistenceAdapter.save(createValidFarm());
saved.deactivate();
persistenceAdapter.save(saved);

testEntityManager.flush();
testEntityManager.clear();

// Assert: @SQLRestriction filters it out
Optional<Farm> found = queryAdapter.findById(saved.getId());
assertFalse(found.isPresent());
```

**Pagination testing (integration):**
```java
persistenceAdapter.save(ProducerFixture.validProducer());
Page<Producer> page = queryAdapter.findAll(PageRequest.of(0, 10));
assertFalse(page.isEmpty());
assertEquals(1, page.getTotalElements());
```

**Controller testing pattern (unit, no Spring context):**
- Controllers tested with plain Mockito — no `MockMvc`, no `@SpringBootTest`
- Facade and mapper mocked with `@Mock`
- Method called directly, `ResponseEntity` inspected for status and body
- This means validation annotations (`@Valid`) are NOT exercised in controller unit tests

---

*Testing analysis: 2026-03-09*
