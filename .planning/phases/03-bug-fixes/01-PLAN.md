---
plan: 1
name: Technical Debt & Bug Fixes
wave: 1
depends_on: []
files_modified: [
    src/main/java/com/safralogic/backend/modules/agrilibrary/api/controller/AgriculturalLibraryController.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/adapter/AgriculturalLibraryPersistenceAdapter.java,
    src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java,
    src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpClientConfig.java,
    src/main/java/com/safralogic/backend/modules/user/application/facade/UserModuleFacadeImpl.java
]
files_created: [
    src/main/java/com/safralogic/backend/modules/user/application/orchestrator/DeactivateUserOrchestrator.java
]
autonomous: true
requirements: [FR-2.1, FR-2.2, FR-2.3, FR-2.4]
---

# Plan 01: Technical Debt & Bug Fixes

Apply critical fixes to controllers, persistence mapping, and nomenclature.

## must_haves
- [ ] `@PostMapping` added to `AgriculturalLibraryController.create()`.
- [ ] `active` field correctly mapped in `AgriculturalLibraryPersistenceAdapter`.
- [ ] `ObjectMapper` injected in AI module (no `new` keyword).
- [ ] "Desactive" renamed to "Deactivate" in the user module.

## Tasks

<task id="3-01-01">
### Fix AgriculturalLibrary API
Update `AgriculturalLibraryController.java`:
- Add `@PostMapping` to `create()` method.
- Add `@ResponseStatus(HttpStatus.CREATED)` to `create()`.
</task>

<task id="3-01-02">
### Fix Persistence Mapping
Update `AgriculturalLibraryPersistenceAdapter.java`:
- In `toJpaEntity`, map `.active(domain.isActive())` instead of hardcoded `true`.
- Ensure the `AgriculturalLibrary` domain entity has an `isActive()` or `getActive()` method.
</task>

<task id="3-01-03">
### Fix AI Module Dependency Injection
Refactor `SpringAiAgentAdapter.java` and `McpClientConfig.java`:
- Remove `new ObjectMapper()`.
- Inject `ObjectMapper` via constructor.
</task>

<task id="3-01-04">
### Rename Desactive to Deactivate
- Rename `DesactiveUserOrchestrator.java` to `DeactivateUserOrchestrator.java`.
- Update class name and constructor injection in `UserModuleFacadeImpl.java`.
</task>

## Verification

- **Automated**: `mvn compile`
- **Grep**: `grep -r "Desactive" src/` should return nothing for user module.
