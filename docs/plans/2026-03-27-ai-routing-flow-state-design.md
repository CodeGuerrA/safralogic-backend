# Design: AI Routing — Stateful Flow para Cadastro de Produtor

**Data:** 2026-03-27
**Problema:** RouterWorker classifica mensagens em isolamento (stateless), perdendo o contexto do fluxo de cadastro de produtor quando o usuário envia dados curtos (email, telefone, CPF) entre mensagens.

---

## Contexto

O `AiService` roteia cada mensagem chamando `RouterWorker.isProducerRegistration(message)`, que classifica **apenas a mensagem atual** — sem histórico. Quando o usuário está no meio de um cadastro e manda `"guilherme@gmail.com"`, o router classifica como GENERAL e roteia para `ChatWorker` (sem memória do cadastro), quebrando o fluxo.

Comportamento esperado para perguntas off-topic durante cadastro ativo: responder normalmente via `ChatWorker` e manter o fluxo de cadastro ativo para quando o usuário retornar.

---

## Decisões de Design

- **Opção A escolhida:** Session State Flag + Router Context-Aware
- Perguntas off-topic durante cadastro ativo → ChatWorker responde, fluxo permanece ATIVO
- Estado in-memory com TTL (aceitável — se app reiniciar, usuário recomeça o cadastro)

---

## Arquitetura

```
AiService.sendMessage(message, userId)
       │
       ▼
FlowStateService.getFlow(userId)
       │
  ┌────┴────────────────────────┐
  │ NONE                        │ REGISTRATION_ACTIVE
  ▼                             ▼
RouterWorker                RouterWorker
.classify(message)          .classifyWithContext(message)
       │                         │
  ┌────┴────┐         ┌──────────┼──────────┐
  │PRODUCER │ GENERAL │REGISTR.  │PRODUCER  │ GENERAL
  │_REG     │         │_DATA     │_REG      │
  ▼         ▼         └────┬─────┘          ▼
set ACTIVE ChatWorker      ▼             ChatWorker
     │              ProducerCreation  (mantém fluxo
     ▼              Worker.guide()     ATIVO)
ProducerCreation
Worker.guide()
     │
     ▼
detecta "✅ cadastrado"?
→ FlowStateService.clearFlow(userId)
```

---

## Componentes

### FlowState (enum — novo)
```
NONE | REGISTRATION_ACTIVE
```

### FlowStateService (novo)
- `ConcurrentHashMap` via Caffeine cache
- TTL: 30 minutos por userId
- Métodos: `getFlow(userId)`, `setFlow(userId, state)`, `clearFlow(userId)`

### RouterWorker (modificado)
- Mantém `classify(message)` → `Boolean` (comportamento atual, 2 categorias)
- Adiciona `classifyWithContext(message)` → `RouteDecision` (3 categorias)

**Prompt do modo context-aware:**
```
You are a message classifier. The user is currently in a producer registration flow.

Categories:
- REGISTRATION_DATA: message contains data for the registration (name, email,
  phone number, CPF, CNPJ, document numbers, confirmations like "yes/correct/ok")
- PRODUCER_REGISTRATION: user explicitly asks to register/add a new producer
- GENERAL: clearly off-topic (agronomic question, soil analysis, unrelated topic)

Reply with ONLY the category name.
```

### RouteDecision (enum — novo)
```
PRODUCER_REGISTRATION | REGISTRATION_DATA | GENERAL
```

### AiService (modificado)
Lógica de roteamento:
1. `fileBase64` presente → `OcrWorker` (sem mudança)
2. `FlowStateService.getFlow(userId) == REGISTRATION_ACTIVE`:
   - `classifyWithContext(message)` → `REGISTRATION_DATA | PRODUCER_REGISTRATION` → `ProducerCreationWorker`
   - `classifyWithContext(message)` → `GENERAL` → `ChatWorker` (fluxo permanece ATIVO)
3. `FlowState == NONE`:
   - `classify(message)` → `PRODUCER_REGISTRATION` → `setFlow(ACTIVE)` + `ProducerCreationWorker`
   - `classify(message)` → `GENERAL` → `ChatWorker`

### ProducerCreationWorker (modificado)
- Recebe `FlowStateService` via injeção
- Inspeciona chunks do stream: ao detectar `"cadastrado com sucesso"`, chama `clearFlow(userId)`
- Ao detectar erro definitivo da tool (CPF duplicado, etc.), também chama `clearFlow(userId)`

### AiConfig (modificado)
- Adiciona bean `routerContextAgent` com o prompt de 3 categorias

---

## Error Handling

| Cenário | Comportamento |
|---|---|
| Router LLM falha (fluxo NONE) | `onErrorReturn(false)` — ChatWorker |
| Router LLM falha (fluxo ATIVO) | `onErrorReturn(REGISTRATION_DATA)` — mantém no cadastro |
| Tool `createProducer` erro definitivo | `clearFlow(userId)` + mensagem explicativa pt-BR |
| Usuário abandona cadastro | TTL 30min do Caffeine limpa automaticamente |
| App reinicia | Estado perdido — usuário recomeça (aceitável) |

---

## Testes

### FlowStateServiceTest (unitário)
- `getFlow` retorna `NONE` para userId novo
- `setFlow` + `getFlow` retorna estado correto
- Estado expira após TTL
- `clearFlow` remove o estado

### RouterWorkerTest (expandir existente)
- `classify("quero cadastrar produtor")` → `PRODUCER_REGISTRATION`
- `classifyWithContext("guilherme@gmail.com")` → `REGISTRATION_DATA`
- `classifyWithContext("11999998888")` → `REGISTRATION_DATA`
- `classifyWithContext("12345678909")` → `REGISTRATION_DATA`
- `classifyWithContext("o que é ferrugem asiática?")` → `GENERAL`
- `classifyWithContext("sim, confirmo")` → `REGISTRATION_DATA`

### AiServiceRoutingTest (integração)
- Fluxo NONE + mensagem de cadastro → ativa fluxo + roteia ProducerCreationWorker
- Fluxo ATIVO + email → ProducerCreationWorker (fluxo mantido)
- Fluxo ATIVO + pergunta agrônomica → ChatWorker (fluxo permanece ATIVO)
- Fluxo ATIVO + retorno ao cadastro → ProducerCreationWorker
- Resposta com "cadastrado com sucesso" → `clearFlow` chamado
- TTL expirado → reclassificado do zero
