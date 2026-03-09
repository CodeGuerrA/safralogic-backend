# Phase 2: Security Enforcement & Auth Hardening - Context

**Gathered:** 2026-03-09
**Status:** Ready for planning

<domain>
## Phase Boundary

This phase addresses the remaining critical security vulnerability by enforcing `authenticated()` on all business endpoints. It focuses on hardening the `SecurityConfig.java` and ensuring that all agricultural management modules (Producers, Farms, Fields, Operations) and the AI Agent require a valid JWT for access.

</domain>

<decisions>
## Implementation Decisions

### Security Enforcement
- **Locked Decision**: Replace all instances of `.permitAll()` with `.authenticated()` for business logic endpoints in `SecurityConfig.java`.
- **Locked Decision**: Maintain public access ONLY for documentation (Swagger/Actuator), Auth/User registration, and identity-related endpoints.
- **Locked Decision**: Ensure that `GET /api/v1/agricultural-libraries` and related endpoints (refactored in Phase 1) are also secured.

### Target Endpoints to Secure
- `/api/v1/producers/**`
- `/api/v1/farms/**`
- `/api/v1/fields/**`
- `/api/v1/operations/**`
- `/v1/agent/**` (AI Agent)

### Claude's Discretion
- Implementation of RBAC (Role-Based Access Control) using `@PreAuthorize` where roles are already defined in `JwtAuthConverter`.

</decisions>

<specifics>
## Specific Ideas

- Perform a smoke test: any unauthenticated request to a secured endpoint MUST return `401 Unauthorized`.
- Ensure `SecurityExceptionHandler` is catching and properly formatting authentication failures.

</specifics>

<deferred>
## Deferred Ideas

- Advanced Audit logging (Phase 3+).
- Multi-tenancy isolation logic (future milestones).

</deferred>

---

*Phase: 02-security-enforcement-auth-hardening*
*Context gathered: 2026-03-09*
