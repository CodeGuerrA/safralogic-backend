# UAT: Phase 1 — Identity Refactoring & Rate Limiting

**Status:** 🏗️ In Progress
**Started:** 2026-03-09
**Core Value:** Secure API identity and protect against abuse.

---

## 🧪 Test Sessions

### Test 1: JWT Identity Extraction (AgriLibrary)
- **Goal:** Verify that `AgriculturalLibraryController` correctly identifies the user via JWT without requiring `userId` in parameters.
- **Requirement:** FR-1.1
- **Status:** ⬜ pending
- **Results:**
  - [ ] `GET /api/v1/agricultural-libraries` called without `userId` param.
  - [ ] Response filtered correctly for the authenticated user.
  - [ ] No `userId` field present in request body for POST/PUT.

### Test 2: IP-based Rate Limiting (General)
- **Goal:** Verify system returns 429 when general request limit (20/min) is exceeded.
- **Requirement:** FR-4.1
- **Status:** ⬜ pending
- **Results:**
  - [ ] 20 requests sent within 1 minute → 200/OK.
  - [ ] 21st request sent within same minute → 429 Too Many Requests.

### Test 3: IP-based Rate Limiting (Auth/Sensitive)
- **Goal:** Verify system returns 429 when auth request limit (10/min) is exceeded.
- **Requirement:** FR-4.2
- **Status:** ⬜ pending
- **Results:**
  - [ ] 10 requests to `/api/v1/auth/login` sent within 1 minute → OK/Error (not 429).
  - [ ] 11th request sent within same minute → 429 Too Many Requests.

---

## 🚩 Issues Found

(None yet)

---

## 🛠️ Diagnosis & Fixes

(None yet)

---
*Last updated: 2026-03-09*
