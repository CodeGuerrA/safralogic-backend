# SafraLogic Backend

## What This Is

SafraLogic Backend is a robust intelligent agricultural management platform built as a Modular Monolith with Java 21 and Spring Boot 3.x. It provides a comprehensive suite of tools for managing producers, farms, fields, and agricultural operations, integrated with AI-driven analysis and WhatsApp communication (via Evolution API).

## Core Value

Empower agricultural producers with intelligent, data-driven insights and streamlined management of farms and fields through a secure, scalable, and modular architectural foundation.

## Requirements

### Validated

<!-- Shipped and confirmed valuable. -->

- ✓ **ARCH-01**: Hexagonal Architecture established with pure domain logic — v0.1
- ✓ **AUTH-01**: Keycloak integration for Identity Management — v0.1
- ✓ **USER-01**: User module with Keycloak synchronization — v0.1
- ✓ **SEC-01**: Global authentication enforcement on business endpoints — v1.0
- ✓ **SEC-02**: Secure identity extraction (JWT) in AgriLibrary — v1.0
- ✓ **RES-01**: IP-based Rate Limiting (Bucket4j) — v1.0
- ✓ **BUG-01**: Resolution of AgriLibrary and User module critical bugs — v1.0

### Active

<!-- Current scope. Building toward these. -->

- [ ] **MIG-01**: Database evolution management via Flyway
- [ ] **TEST-01**: Robust test coverage for AI and Orchestrator modules
- [ ] **CONT-01**: Contact management module with CRUD and CSV import
- [ ] **INST-01**: WhatsApp Instance management via Evolution API
- [ ] **CAMP-01**: Campaign lifecycle management and messaging engine
- [ ] **ENG-01**: Engagement/Chat module for real-time communication
- [ ] **INT-01**: External CRM integration (Agendor)

### Out of Scope

- **FRONT-01**: Frontend implementation — This is strictly a backend project.
- **MOBILE-01**: Native mobile apps — Focused on Web-first API.

## Context

Shipped Milestone v1.0 (Security & Quality baseline) on 2026-03-09.
The system is now "Secure by Default" with IP-based rate limiting and JWT-mandatory business endpoints.
Refactored AgriLibrary to use Keycloak IDs directly.

## Constraints

- **Tech Stack**: Java 21, Spring Boot 3.x, PostgreSQL, Redis, Keycloak.
- **Architecture**: Hexagonal (Ports & Adapters) with Domain-Driven Design (DDD).
- **Security**: Stateless JWT-based authentication, Keycloak as IdP.
- **Rate Limiting**: In-process Bucket4j.

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Hexagonal Architecture | Decouples business logic from frameworks and external APIs. | ✓ Good |
| Modular Monolith | Balances simplicity of deployment with logical separation of concerns. | ✓ Good |
| Keycloak as IdP | Offloads complex identity management to a battle-tested solution. | ✓ Good |
| String userId in AgriLibrary | Aligned with Keycloak UUIDs to eliminate ID spoofing. | ✓ Good |
| IP-based Rate Limiting | Protects infrastructure and OpenAI costs without external infra. | ✓ Good |

---
*Last updated: 2026-03-09 after v1.0 milestone*
