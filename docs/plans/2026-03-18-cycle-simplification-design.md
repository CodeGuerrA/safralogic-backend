# Design — Simplificação do Módulo Cycle

**Data:** 2026-03-18
**Status:** Aprovado

## Contexto

O frontend usará o módulo cycle apenas para iniciar e finalizar safras. Histórico de ciclos do talhão também é necessário. Busca por ID individual e deleção são removidos.

## API Final (3 endpoints)

| Método | Rota | Ação |
|--------|------|------|
| `POST` | `/fields/{fieldId}/cycles` | Iniciar ciclo |
| `PUT` | `/cycles/{id}/finalize` | Finalizar ciclo |
| `GET` | `/fields/{fieldId}/cycles` | Histórico do talhão |

## Geração Automática do Nome

O backend gera o nome da safra a partir de `culture` (obtida do talhão) + `startDate` enviada pelo frontend.

**Regra:**
- `startDate.month >= 7` → `"Safra {Culture} {year}/{(year+1) % 100}"`
- `startDate.month < 7`  → `"Safra {Culture} {year-1}/{year % 100}"`

**Exemplos:**
- Soja + 2025-10-01 → `"Safra Soja 2025/26"`
- Milho + 2026-02-15 → `"Safra Milho 2025/26"`

`CreateCycleRequest` passa a ter apenas `startDate` (sem campo `name`).

## Camadas Removidas

- `FindCycleService` + teste (lógica absorvida pelo `CompleteCycleService`)
- `DeleteCycleService` + teste
- `UpdateCycleService` + teste
- `UpdateCycleDomainRequest`
- `UpdateCycleRequest` (API DTO)
- `CycleDeletePort`
- Endpoints: `GET /cycles/{id}` e `DELETE /cycles/{id}`

## Camadas Adicionadas

- `CompleteCycleService` — busca ciclo, valida ACTIVE, seta COMPLETED + endDate=hoje
- `CompleteCycleDomainRequest(Long cycleId)` — record simples

## Camadas Modificadas

- `CreateCycleRequest` → remove `name`, mantém apenas `startDate`
- `CreateCycleService` → gera nome automaticamente pela regra acima
- `CreateCycleDomainRequest` → remove campo `name`
- `CycleModuleFacade` → remove `findCycleById`, `deleteCycle`, `updateCycle`; adiciona `completeCycle`
- `CycleModuleFacadeImpl` → idem
- `CycleController` → apenas 3 endpoints
