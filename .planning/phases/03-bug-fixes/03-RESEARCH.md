# Phase 3: Bug Fixes - Research

## 1. AgriculturalLibrary Persistence
- **Current**: `toJpaEntity` in `AgriculturalLibraryPersistenceAdapter` uses `.active(true)` hardcoded in the builder.
- **Fix**: Replace with `.active(domain.isActive())` or similar mapping from domain entity.

## 2. Nomenclature Standardization
- **File**: `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/DesactiveUserOrchestrator.java`
- **References found**: 
    - `UserModuleFacadeImpl.java` (import and field name `deleteUserOrchestrator`).
- **Fix**: Rename file and class to `DeactivateUserOrchestrator`, update variable name in Facade.

## 3. AI Module Dependencies
- **SpringAiAgentAdapter**: `private static final ObjectMapper MAPPER = new ObjectMapper();`.
- **McpClientConfig**: `ObjectMapper objectMapper = new ObjectMapper()...`.
- **Fix**: Remove `static` and `new` keywords. Inject `ObjectMapper` via constructor.

## 4. AgriculturalLibrary Controller
- **Method**: `create()`
- **Missing**: `@PostMapping` and `@ResponseStatus(HttpStatus.CREATED)`.
- **Fix**: Apply annotations.

---
*Research completed: 2026-03-09*
