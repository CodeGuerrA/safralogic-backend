# SafraLogic Backend

## What This Is

Backend API para um sistema agrícola com IA. Fornece gerenciamento de produtores, fazendas, talhões e operações agrícolas, além de um agente IA multiagente (Spring AI + MCP) capaz de realizar análises agronômicas via 10 ferramentas especializadas. Usado por profissionais do agronegócio e consultores agrônomos.

## Core Value

O agente IA deve entregar análises agronômicas precisas e rastreáveis — se o agente falhar ou produzir respostas incorretas, o produto perde sua proposta de valor central.

## Current Milestone: v1.0 Security & Quality

**Goal:** Tornar o sistema seguro, confiável e testado antes de crescer em funcionalidades.

**Target features:**
- Enforçar autenticação JWT em todos os endpoints de negócio
- Corrigir bugs conhecidos (agrilibrary create, active hardcode, ObjectMapper, typo)
- Adicionar cobertura de testes (módulo AI, agrilibrary, SaveUserOrchestrator)
- Introduzir Flyway para gestão de migrations e corrigir configurações de produção

## Requirements

### Validated

<!-- Shipped and confirmed working from codebase analysis. -->

- ✓ User can sign up, log in, and receive JWT token — codebase v0
- ✓ User can reset password via email recovery code — codebase v0
- ✓ User session is stateless (JWT-based) — codebase v0
- ✓ User receives welcome email on registration — codebase v0
- ✓ User can create, view, update, and soft-delete agricultural producers — codebase v0
- ✓ User can search producers by name or document — codebase v0
- ✓ User can create, view, update, and soft-delete farms (belonging to a producer) — codebase v0
- ✓ User can create, view, update, and soft-delete talhões/fields (belonging to a farm) — codebase v0
- ✓ User can create, view, update, and soft-delete agricultural operations (belonging to a field) — codebase v0
- ✓ User can view and search agricultural library items — codebase v0
- ✓ User can chat with an agronomic AI agent via SSE streaming — codebase v0
- ✓ AI agent performs agronomic calculations via 10 MCP tools (Cerrado/Embrapa) — codebase v0

### Active

<!-- Milestone v1.0 — Security & Quality -->

- [ ] All business endpoints (producers, farms, fields, operations) require authenticated JWT
- [ ] AI chat endpoint requires authenticated JWT
- [ ] Agrilibrary userId is extracted from JWT principal (not request param — IDOR fix)
- [ ] Rate limiting on auth endpoints (login, forgot-password) against brute-force
- [ ] Rate limiting on AI chat endpoint against OpenAI cost abuse
- [ ] Agrilibrary create endpoint is reachable (@PostMapping added)
- [ ] Agrilibrary soft-delete is safe (active field mapped from entity, not hardcoded true)
- [ ] AI module uses Spring-managed ObjectMapper bean (no duplicate instances)
- [ ] DeactivateUserOrchestrator class renamed correctly (typo fixed)
- [ ] isSimpleConversation() routing logic has unit test coverage
- [ ] AI agent pipeline (Category 3 flow: Expert → Reviewer) has unit tests
- [ ] Agrilibrary module has service and controller tests
- [ ] SaveUserOrchestrator rollback behavior is tested
- [ ] Flyway manages all database schema migrations
- [ ] ddl-auto=validate in production (no more schema auto-update)
- [ ] show-sql disabled outside dev profile

### Out of Scope

- New business modules (harvest, soil analysis, etc.) — focus on quality first
- Spring AI upgrade (GA) — stay on 1.0.0-M6 for this milestone, upgrade separately
- Mobile/frontend concerns — backend only
- OAuth2 social login — email/password sufficient for now

## Context

- Hexagonal architecture (7 modules): user, producer, farm, field, operation, agrilibrary, ai
- Spring Boot 3.4.3 + Java 21 + Spring AI 1.0.0-M6 (milestone build)
- MCP Python server at `/home/carlos-garcia/Documentos/mcp_agronomia/` — 10 agronomic tools (Cerrado/Embrapa)
- Keycloak for identity, PostgreSQL for persistence, Redis for session tokens
- Current critical security gap: all `/api/v1/producers/`, `/api/v1/farms/`, `/api/v1/fields/`, `/api/v1/operations/**` are `permitAll()` despite being intended as private
- AI module has zero automated tests — highest risk area given it's the core product

## Constraints

- **Tech stack**: Spring Boot 3.4.3, Java 21 — no framework upgrades this milestone
- **Spring AI**: Stay on 1.0.0-M6 — API surface will change on GA, handle separately
- **Database**: PostgreSQL in production, H2 for tests — Flyway must support both
- **Security**: Keycloak JWT — do not replace auth mechanism, just enforce it correctly
- **Rate limiting**: Must not break existing test suites or require infrastructure changes (use in-process solution like Bucket4j)

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Hexagonal architecture | Testability, module isolation, framework independence | ✓ Good — consistent across all 7 modules |
| Spring AI 1.0.0-M6 | Best MCP client support available at build time | ⚠️ Revisit — milestone API, will need upgrade to GA |
| Keycloak for identity | Enterprise-grade auth, role management | ✓ Good — working well |
| Java orchestration for AI pipeline | Avoids LLM routing unreliability for CATEGORY 3 | ✓ Good — pipeline is deterministic |
| Flyway for migrations (new) | Safe production schema management, audit trail | — Pending |
| Bucket4j for rate limiting (new) | In-process, no infrastructure dependency | — Pending |

---
*Last updated: 2026-03-09 — Milestone v1.0 started*
