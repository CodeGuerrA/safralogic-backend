---
plan: 1
name: Global Security Hardening
wave: 1
depends_on: []
files_modified: [src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java]
files_created: []
autonomous: true
requirements: [FR-1.2, FR-1.3, FR-1.4, FR-4.3]
---

# Plan 01: Global Security Hardening

Enforce authentication on all business endpoints and standardize security exception handling.

## must_haves
- [ ] `permitAll()` removed for all `/api/v1/...` and `/v1/agent/...` business paths.
- [ ] Documentation and Auth registration paths remain public.
- [ ] Any request without a valid JWT to a secured endpoint returns 401.

## Tasks

<task id="2-01-01">
### Hardening SecurityConfig.java
Update `SecurityConfig.java` to secure all business modules.
- Secure `/api/v1/producers/**`.
- Secure `/api/v1/farms/**`.
- Secure `/api/v1/fields/**`.
- Secure `/api/v1/operations/**`.
- Secure `/api/v1/agricultural-libraries/**`.
- Secure `/v1/agent/**`.
- Keep Whitelist: `/api/v1/users` (POST), `/api/v1/users/*/password`, `/api/v1/users/initial-password`, `/api/v1/auth/**`, Swagger, Actuator.
</task>

<task id="2-01-02">
### Verify Exception Handling
Check if `SecurityConfig` needs an explicit `.exceptionHandling()` block to delegate to `SecurityExceptionHandler` for 401/403 errors if they are not being caught automatically.
</task>

## Verification

- **Automated**: `mvn test -Dtest=SecurityConfigTest` (stubs to be created in Wave 0).
- **Manual**: Use curl to verify 401 on secured paths.
