---
phase: 2
slug: security-enforcement-auth-hardening
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-03-09
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for security enforcement.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 + MockMvc |
| **Config file** | pom.xml |
| **Quick run command** | `mvn test -Dtest="SecurityConfigTest"` |
| **Full suite command** | `mvn test` |
| **Estimated runtime** | ~20 seconds |

---

## Sampling Rate

- **After every task commit:** Run `mvn compile`
- **After every plan wave:** Run `mvn test -Dtest="SecurityConfigTest"`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 2-01-01 | 01 | 1 | FR-1.2 | unit | `mvn test -Dtest=SecurityConfigTest` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/java/com/safralogic/backend/shared/config/security/SecurityConfigTest.java` — Integration tests verifying that secured endpoints return 401 when called without token.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| AI Chat Auth | FR-1.2 | SSE Context | Call `/v1/agent/chat` without Bearer token and verify it fails with 401. |
| Producer Auth | FR-1.2 | Smoke test | Call `GET /api/v1/producers` without token and verify 401. |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 30s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
