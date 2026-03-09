# Phase 2: Security Enforcement & Auth Hardening - Research

## 1. Security Configuration Overhaul

### Goal
Switch from a "Permissive by Default" state to a "Secure by Default" state.

### Implementation Strategy
Modify `SecurityConfig.java` to explicitly define authenticated paths.

**Secured Endpoints**:
- `GET/POST/PUT/DELETE /api/v1/producers/**` -> `.authenticated()`
- `GET/POST/PUT/DELETE /api/v1/farms/**` -> `.authenticated()`
- `GET/POST/PUT/DELETE /api/v1/fields/**` -> `.authenticated()`
- `GET/POST/PUT/DELETE /api/v1/operations/**` -> `.authenticated()`
- `GET/POST/PUT/DELETE /api/v1/agricultural-libraries/**` -> `.authenticated()`
- `POST /v1/agent/chat` -> `.authenticated()`

**Whitelisted Endpoints (Public)**:
- Auth: `/api/v1/auth/**`, `/api/v1/users` (Registration), `/api/v1/users/*/password`, `/api/v1/users/initial-password`
- Docs: `/swagger-ui/**`, `/v3/api-docs/**`
- Health: `/actuator/health`, `/actuator/info`

## 2. Handling Authentication Failures

### Standardizing Errors
Ensure that `401 Unauthorized` and `403 Forbidden` return consistent JSON bodies using the `SecurityExceptionHandler`.

### Configuration
```java
.exceptionHandling(exceptions -> exceptions
    .authenticationEntryPoint(new CustomAuthenticationEntryPoint()) // For 401
    .accessDeniedHandler(new CustomAccessDeniedHandler())           // For 403
)
```

## 3. Validation Strategy

### Technical Validation
- **Manual Verification**: Use `curl` without a token to verify `401` on `/api/v1/producers`.
- **Manual Verification**: Use a valid token to verify `200` on same endpoint.
- **SSE Verification**: Verify that the AI chat endpoint (`/v1/agent/chat`) requires a token and returns `401` if missing (Note: SSE via browser sometimes requires special handling if token is in query param, but project standard is Bearer header).

---
*Research completed: 2026-03-09*
