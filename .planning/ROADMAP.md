# Roadmap — SafraLogic Backend

## Milestone v1.0 — Security & Quality

**Goal:** Secure the API identity, fix known bugs, and harden the security infrastructure.
**Status:** 🏁 Partially Completed (Phases 1-3)
**Completed on:** 2026-03-09

---

## Phase 1 — Identity Refactoring & Rate Limiting
**Status:** ✅ COMPLETED
- Refactored `AgriculturalLibrary` to use String identity from JWT.
- Implemented `Bucket4j` rate limiting filter (10/min auth, 20/min general).

## Phase 2 — Security Enforcement & Auth Hardening
**Status:** ✅ COMPLETED
- Hardened `SecurityConfig.java` to enforce `.authenticated()` globally on business modules.
- Preserved whitelist for Auth, User Creation, and Documentation.

## Phase 3 — Bug Fixes
**Status:** ✅ COMPLETED
- Fixed AgriculturalLibrary create endpoint annotations.
- Fixed persistence mapping for the `active` flag.
- Refactored AI module to use Spring-managed `ObjectMapper`.
- Standardized user module nomenclature (DeactivateOrchestrator).

---

## DEFERRED TO FUTURE CYCLE

### Phase 4 — Database Migrations & Production Config
**Goal:** Introduce Flyway to manage schema history and switch to `ddl-auto=validate`.

### Phase 5 — Test Coverage: AI & Orchestrator
**Goal:** Add unit and integration tests for the AI module and business orchestrators.

---
**Cycle Finalized: 2026-03-09**
