---
phase: 3
slug: bug-fixes
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-03-09
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for critical bug fixes.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 + MockMvc |
| **Config file** | pom.xml |
| **Quick run command** | `mvn compile` |
| **Full suite command** | `mvn test` |
| **Estimated runtime** | ~20 seconds |

---

## Sampling Rate

- **After every task commit:** Run `mvn compile`
- **After every plan wave:** Run `mvn compile`
- **Before `/gsd:verify-work`:** Compile must be clean, no "Desactive" in grep.
- **Max feedback latency:** 20 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 3-01-01 | 01 | 1 | FR-2.1 | compile | `mvn compile` | ✅ | ⬜ pending |
| 3-01-04 | 01 | 1 | FR-2.4 | grep | `grep -r "Desactive" .` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- None — Fixes are verifiable via compilation and manual grep.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Create Library Status | FR-2.1 | API annotation | Verify via Swagger that `POST` is available for creation. |
| Persistence Active Flag | FR-2.2 | DB check | Perform an update and verify the `active` flag remains correct in DB. |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 30s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
