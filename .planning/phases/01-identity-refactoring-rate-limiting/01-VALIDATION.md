---
phase: 1
slug: identity-refactoring-rate-limiting
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-03-09
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 + MockMvc + Mockito |
| **Config file** | pom.xml |
| **Quick run command** | `mvn test -pl . -Dtest="RateLimitingFilterTest,AgriculturalLibraryControllerTest"` |
| **Full suite command** | `mvn test` |
| **Estimated runtime** | ~30 seconds |

---

## Sampling Rate

- **After every task commit:** Run `mvn test -pl . -Dtest="*Test"`
- **After every plan wave:** Run `mvn test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 1-01-01 | 01 | 1 | FR-4.1 | unit | `mvn test -Dtest=RateLimitingFilterTest` | ❌ W0 | ⬜ pending |
| 1-02-01 | 02 | 2 | FR-1.1 | integration | `mvn test -Dtest=AgriculturalLibraryControllerTest` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/java/com/safralogic/backend/shared/config/security/filter/RateLimitingFilterTest.java` — stubs for FR-4.1, FR-4.2
- [ ] `src/test/java/com/safralogic/backend/modules/agrilibrary/api/controller/AgriculturalLibraryControllerTest.java` — stubs for FR-1.1

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| IP-based Rate Limit | FR-4.1 | Browser context | Use Postman to spam the `/v1/agent/chat` endpoint 21 times and verify 429 status. |
| JWT Identity Extraction | FR-1.1 | Real IdP sync | Log in via Keycloak, call `GET /api/v1/agricultural-libraries` and verify own data returns. |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
