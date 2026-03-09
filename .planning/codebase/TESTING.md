# Codebase: Testing — SafraLogic Backend

## Test Strategy

### Frameworks
- **Core**: JUnit 5.
- **Mocking**: Mockito.
- **Web**: MockMvc for Controller/Integration testing.

### Patterns
- **Unit Tests**: Focus on Application Services and Domain logic.
- **Integration Tests**: Focus on Controllers and Security configurations.
- **Mocking Strategy**: All external services (Keycloak, OpenAI, MCP) MUST be mocked in the test suite to ensure speed and reliability.

## Coverage State

| Module | Unit Coverage | Integration Coverage | Notes |
|--------|---------------|----------------------|-------|
| `user` | High | High | Core IAM logic well-tested. |
| `producer` | Medium | Medium | Standard CRUD coverage. |
| `ai` | ⚠️ Low | ⚠️ Low | Complex agentic pipeline needs coverage (Scheduled for Phase 5). |
| `agrilibrary`| Medium | Medium | Recently refactored identity logic. |

---
*Last updated: 2026-03-09*
