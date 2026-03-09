# Phase 1: Identity Refactoring & Rate Limiting - Research

## 1. User Identity Extraction

### Current State
- `AgriculturalLibraryController` expects `Long userId` via `@RequestParam`.
- `UserJpaEntity` uses `String keycloakId` as its primary key.
- There is a disconnect between the `String` ID in the `user` module and the `Long` ID used in `agrilibrary`.

### Implementation Strategy
- To extract the identity securely, we will use `JwtAuthenticationToken` provided by Spring Security.
- The `username` or `sub` claim from the JWT will be extracted using `Authentication.getName()`.
- **CRITICAL**: Given the current codebase state where `agrilibrary` expects a `Long`, but the `user` module uses a `String`, we have two options:
    1. Update `agrilibrary` to use `String userId` (Keycloak ID) everywhere.
    2. Maintain a mapping.
- **Decision**: Since `agrilibrary` is currently isolated and lacks tests, the most robust path is to refactor it to use `String userId` to match the `user` module's `keycloakId`. This avoids unnecessary mapping and aligns with the Keycloak-centric security model.

### Code Pattern
```java
public AgriculturalLibraryResponse create(
        @RequestBody @Valid AgriculturalLibraryRequest request,
        Authentication authentication) {
    String keycloakId = authentication.getName();
    // ...
}
```

## 2. Rate Limiting with Bucket4j

### Dependency
Add to `pom.xml`:
```xml
<dependency>
    <groupId>com.bucket4j</groupId>
    <artifactId>bucket4j_jdk17-core</artifactId>
    <version>8.10.1</version>
</dependency>
```

### Filter Implementation
- Create `RateLimitingFilter` in `shared.config.security.filter`.
- Use a `ConcurrentHashMap` to store buckets per IP.
- Identify IP using `X-Forwarded-For` header or `remoteAddr`.
- **Limits**:
    - Sensitive (Auth/User creation): 10 req/min.
    - AI / General: 20 req/min.

## 3. Necessary Changes

### AgriculturalLibrary Module
- **Controller**: Update all methods to remove `Long userId` parameter and use `Authentication`.
- **Request DTO**: Remove `userId` field.
- **Entity**: Change `userId` type from `Long` to `String`.
- **JPA Entity**: Change `user_id` column type to `VARCHAR` (handled by JPA auto-ddl for now).
- **Mapper**: Update to handle the `String` ID.
- **Services/Ports**: Update method signatures to accept `String userId`.

### Shared Config
- Register `RateLimitingFilter` in `SecurityConfig`.

## 4. Validation Strategy

### Technical Validation
- **Unit Tests**: Update existing (if any) or create new tests for the Filter logic.
- **Integration Tests**: Verify that `429` is returned when limits are exceeded.
- **Manual Verification**:
    - Call `GET /api/v1/agricultural-libraries` without `userId` param but with valid JWT.
    - Spam the AI endpoint to trigger `429`.

---
*Research completed: 2026-03-09*
