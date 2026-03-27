# OcrWorker Refactoring — Design Document

**Date:** 2026-03-27
**Status:** Approved
**Goal:** Refatorar OcrWorker para extração 100% adaptativa de laudos de análise de solo de qualquer laboratório do Brasil, usando pipeline de duas etapas.

---

## Decisões de Design

| Questão | Decisão |
|---|---|
| Suporte a labs | Qualquer laboratório do Brasil |
| Schema de saída | 100% adaptativo — detecta o que o lab fornece |
| Pipeline | Duas etapas (Vision → normalização) |
| Metadados | Bloco básico antes das tabelas: nome do lab, data do laudo, número de amostras |
| Orquestração | OcrWorker encapsula as duas etapas; AiService sem mudanças |

---

## Arquitetura

```
POST /api/v1/ai/stream
        │
        ▼
   AiService.sendMessage()          ← sem mudanças
        │  fileBase64 presente
        ▼
   OcrWorker.extractTextStream()    ← fachada pública, orquestra internamente
        │
        ├── Step 1: ocrAgent (Vision/Claude)
        │      └── Mono<String> rawJson
        │
        └── Step 2: normalizationAgent (text-only)
               └── Flux<String>  ← stream direto ao usuário
```

---

## Formato rawJson (Step 1 → Step 2)

```json
{
  "lab": "Nome do Laboratório",
  "data_laudo": "YYYY-MM-DD",
  "num_amostras": 6,
  "amostras": [
    {
      "id": "IDENTIFICADOR",
      "campos": {
        "NOME_COLUNA_ORIGINAL_DO_LAB": "valor"
      }
    }
  ]
}
```

O Step 1 preserva os nomes de coluna exatamente como aparecem no laudo. O Step 2 decide quais tabelas criar e como agrupar os campos — schema 100% adaptativo.

---

## Componentes

### OcrWorker (reescrito)
- `private static final String EXTRACTION_PROMPT` — instrui Vision a extrair tudo em JSON bruto, preservando nomes de colunas originais
- Valida input antes de chamar Vision (MIME allowlist, base64, null)
- Step 1: `ocrAgent.prompt().system(...).user(u -> u.text(...).media(...)).call().content()` → `Mono<String>`
- Step 2: `soilAnalysisWorker.normalizeStream(rawJson)` → `Flux<String>`
- Pipeline: `extractRaw().flatMapMany(soilAnalysisWorker::normalizeStream)`

### SoilAnalysisWorker (reescrito)
- `private static final String NORMALIZATION_PROMPT` — instrui LLM a criar tabelas adaptativas com base no rawJson
- Remove sample IDs hardcoded
- Método público: `normalizeStream(String rawJson)` → `Flux<String>`
- Saída: bloco de metadados + tabelas Markdown adaptativas

### AiConfig (ajuste mínimo)
- Remove `defaultSystem(...)` do bean `ocrAgent` (era dead code — sempre sobrescrito por OcrWorker)
- Adiciona bean `normalizationAgent` (text-only, sem vision)

### AiService, AiController, ChatRequest
- **Sem mudanças**

---

## MIME Allowlist

```
image/jpeg, image/png, image/webp, image/gif, application/pdf
```

---

## Error Handling

| Cenário | Comportamento |
|---|---|
| `fileBase64` null ou vazio | `Flux.error(AiIntegrationException)` |
| Base64 inválido | `Flux.error(AiIntegrationException)` |
| MIME não suportado | `Flux.error(AiIntegrationException)` |
| Vision API falha | `.onErrorMap()` → `AiIntegrationException` |
| Step 1 retorna vazio | `Flux.error(AiIntegrationException)` |

Nenhum `Flux.empty()` silencioso.

---

## Testes

**OcrWorkerTest:**
- File válido → delega Step 1 e Step 2
- base64 inválido → `AiIntegrationException`
- MIME não suportado → `AiIntegrationException`
- null → `AiIntegrationException`

**SoilAnalysisWorkerTest:**
- rawJson bem formado → stream com metadados + tabelas
- rawJson vazio → erro

Todos unitários com Mockito + StepVerifier. Sem testes de integração com Spring context.

---

## Tech Stack

- Spring AI 1.1.3
- Spring WebFlux (Flux/Mono)
- Mockito + JUnit 5 + reactor-test
