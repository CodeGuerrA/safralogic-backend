# Phase 3: Bug Fixes - Context

**Gathered:** 2026-03-09
**Status:** Ready for planning

<domain>
## Phase Boundary

This phase focuses on resolving four specific technical issues identified during the codebase mapping. These fixes improve API correctness, data integrity in the persistence layer, dependency management in the AI module, and overall code professionalism through nomenclature standardization.

</domain>

<decisions>
## Implementation Decisions

### 1. AgriculturalLibrary API Correctness
- **Issue**: `create()` method in `AgriculturalLibraryController` is missing `@PostMapping` and correct `HttpStatus`.
- **Decision**: Add `@PostMapping` and `@ResponseStatus(HttpStatus.CREATED)`.

### 2. Persistence Data Integrity
- **Issue**: `AgriculturalLibraryPersistenceAdapter` hardcodes `active=true` during updates, ignoring the actual domain state.
- **Decision**: Map the `active` field from the domain entity to the JPA entity during saves/updates.

### 3. Dependency Management (AI Module)
- **Issue**: `SpringAiAgentAdapter` and `McpClientConfig` use `new ObjectMapper()`, bypassing Spring's managed beans.
- **Decision**: Inject the Spring-managed `ObjectMapper` via constructor.

### 4. Nomenclature Standardization
- **Issue**: Typo in `DesactiveUserOrchestrator.java` (Portuguese-English mix).
- **Decision**: Rename class and file to `DeactivateUserOrchestrator.java` and update all references.

</decisions>

<specifics>
## Specific Ideas

- Ensure no usages of "Desactive" remain in the codebase.
- Verify that updating an `AgriculturalLibrary` item with `active=false` persists the false value.

</specifics>

<deferred>
## Deferred Ideas

- Global refactoring of other "Desactive" terms if found outside the user module (handled in later cleanup phases).

</deferred>

---

*Phase: 03-bug-fixes*
*Context gathered: 2026-03-09*
