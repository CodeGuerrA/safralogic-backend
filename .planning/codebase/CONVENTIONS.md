# Codebase: Conventions — SafraLogic Backend

## Coding Standards

### Dependency Injection
- **Rule**: Use constructor injection via Lombok's `@RequiredArgsConstructor`.
- **Prohibited**: Field injection (`@Autowired` on private fields) is strictly forbidden.

### Naming Conventions
- **DTOs**: Use suffixes `Request` and `Response`.
- **Prohibited**: Avoid `DTO` or `VO` suffixes.
- **Layers**: Interfaces should be concise (e.g., `AgriculturalLibraryFacade`), implementations use the `Impl` suffix or specific type (e.g., `AgriculturalLibraryFacadeImpl`, `JpaPersistenceAdapter`).

### Identity & Security
- **Identity Pattern**: Extract user identity from the `Authentication` context using `authentication.getName()`.
- **Reference**: All modules must reference the authenticated user via their Keycloak UUID (String).

## API Guidelines

- **Stateless**: The API is strictly stateless using JWT.
- **Errors**: Return standardized error responses using the `AdvancedGlobalExceptionHandler`.
- **Logging**: Mask PII (emails, names) in logs at INFO level and above.

---
*Last updated: 2026-03-09*
