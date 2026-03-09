# Phase 1: Identity Refactoring & Rate Limiting - Context

**Gathered:** 2026-03-09
**Status:** Ready for planning

<domain>
## Phase Boundary

This phase delivers a secure identity extraction mechanism for the agricultural library module and a robust rate limiting infrastructure using Bucket4j. It focuses on removing insecure `@RequestParam userId` dependencies and protecting the system from brute-force and excessive AI API costs.

</domain>

<decisions>
## Implementation Decisions

### Identity Management
- **Locked Decision**: Remove `userId` from `AgriculturalLibraryRequest` and all `AgriculturalLibraryController` query parameters.
- **Locked Decision**: Use `Authentication.getName()` from Spring Security Context to identify the current user in the backend.
- **Locked Decision**: Map the string identity (from JWT `sub` or `preferred_username`) to the internal `Long userId` (this might require a lookup or assuming the token `sub` is the ID if configured as such in Keycloak).
- **Claude's Discretion**: Choose between injecting `Authentication` directly in the Controller methods or using a `SecurityUtils` component.

### Rate Limiting
- **Locked Decision**: Use `Bucket4j` library for rate limiting.
- **Locked Decision**: Implement as a `jakarta.servlet.Filter` to intercept requests early.
- **Locked Decision**: Key buckets by client IP address.
- **Locked Decision**: Limit sensitive/auth endpoints to 10 requests per minute.
- **Locked Decision**: Limit general/AI endpoints to 20 requests per minute.

### Dependencies
- **Locked Decision**: Add `com.bucket4j:bucket4j-core` to `pom.xml`.

</decisions>

<specifics>
## Specific Ideas

- Ensure `RateLimitingFilter` returns `429 Too Many Requests` with a clear message.
- Update `AgriculturalLibraryMapper` and `AgriculturalLibraryFacade` to accommodate the change in how `userId` is provided.

</specifics>

<deferred>
## Deferred Ideas

- Global `authenticated()` enforcement (Phase 2).
- RBAC granular checks (Phase 2).

</deferred>

---

*Phase: 01-identity-refactoring-rate-limiting*
*Context gathered: 2026-03-09*
