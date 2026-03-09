---
plan: 1
name: Infrastructure - Rate Limiting & Dependencies
wave: 1
depends_on: []
files_modified: [pom.xml, src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java]
files_created: [src/main/java/com/safralogic/backend/shared/config/security/filter/RateLimitingFilter.java]
autonomous: true
requirements: [FR-4.1, FR-4.2]
---

# Plan 01: Infrastructure - Rate Limiting & Dependencies

Implement the core rate limiting infrastructure using Bucket4j to protect the API from abuse.

## must_haves
- [ ] `bucket4j_jdk17-core` added to `pom.xml`.
- [ ] `RateLimitingFilter` implemented with IP-based bucket identification.
- [ ] `429 Too Many Requests` status returned when limits exceeded.
- [ ] Filter correctly registered in `SecurityConfig`.

## Tasks

<task id="1-01-01">
### Add Bucket4j Dependency
Update `pom.xml` to include the `bucket4j_jdk17-core` dependency.
</task>

<task id="1-01-02">
### Implement RateLimitingFilter
Create `com.safralogic.backend.shared.config.security.filter.RateLimitingFilter`.
- Use `ConcurrentHashMap` for bucket storage.
- Key by IP (`X-Forwarded-For` or `remoteAddr`).
- Set limits: 10 req/min for `/api/v1/auth/**`, 20 req/min for others.
</task>

<task id="1-01-03">
### Register Filter in SecurityConfig
Inject the `RateLimitingFilter` into `SecurityConfig` and add it to the filter chain (e.g., `addFilterBefore` Bearer authentication).
</task>

## Verification

- **Automated**: `mvn test -Dtest=RateLimitingFilterTest` (to be created in Plan 02/Wave 0).
- **Manual**: Spam endpoints using curl and check for 429 response.
