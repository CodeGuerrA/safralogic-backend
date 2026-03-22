# Design: Builder + Strategy + Factory no Módulo de AI

**Data:** 2026-03-22
**Escopo:** Módulo `ai` — refatoração em 3 fases incrementais
**Motivação:** Eliminar boilerplate de setup de `ChatClient`, desacoplar seleção de modelos de IA dos workers, e preparar o Supervisor para suportar múltiplos domínios sem modificação.

---

## Contexto

### Estado atual

Três componentes do módulo de AI configuram `ChatClient` de forma repetitiva e com modelos hardcoded:

| Componente | Modelo hardcoded |
|---|---|
| `SpringAiAgentAdapter` (Supervisor) | `gpt-4o-mini` |
| `AgronomicExpertWorker` | `gpt-4o` |
| `ReviewerAgentWorker` | `gpt-4o-mini` |

O Supervisor conhece diretamente `AgronomicExpertWorker` por tipo concreto, impedindo extensão sem modificação.

### Problemas

1. **Boilerplate repetido** — `OpenAiChatOptions.builder().model(...).temperature(0.0).build()` em cada worker.
2. **Modelo hardcoded** — trocar de provider (ex: Claude) exige abrir cada arquivo.
3. **Acoplamento no Supervisor** — `private final AgronomicExpertWorker expertWorker` impede adicionar novos domínios sem alterar o Supervisor.

---

## Abordagem: 3 fases incrementais

Ordem decidida com base em dependência técnica: Builder é fundação para Strategy; ambos são fundação para Factory.

---

## Fase 1 — Builder Pattern

### Objetivo

Eliminar o boilerplate de criação de `ChatClient` nos workers. Centralizar defaults.

### Nova classe: `AgentBuilder`

**Pacote:** `ai/infrastructure/adapter/builder/AgentBuilder.java`

API fluente que encapsula `ChatClient.Builder` do Spring AI:

```java
// Antes (repetido em cada worker):
builder
    .defaultSystem(SYSTEM_PROMPT)
    .defaultOptions(OpenAiChatOptions.builder()
        .model("gpt-4o")
        .temperature(0.0)
        .build())
    .defaultTools(mcpToolCallbacks)
    .build();

// Depois:
new AgentBuilder(builder)
    .systemPrompt(SYSTEM_PROMPT)
    .model("gpt-4o")
    .tools(mcpToolCallbacks)
    .build();
```

**Responsabilidades:**
- `systemPrompt(String)` — define o system prompt
- `model(String)` — define o modelo
- `temperature(double)` — define temperatura (default: `0.0`)
- `tools(List<ToolCallback>)` — registra ferramentas MCP
- `functionNames(String...)` — registra function beans por nome
- `build()` — retorna `ChatClient` configurado

### Arquivos modificados

| Arquivo | Mudança |
|---|---|
| `AgentBuilder.java` | Novo |
| `AgronomicExpertWorker.java` | Usa `AgentBuilder` no construtor |
| `ReviewerAgentWorker.java` | Usa `AgentBuilder` no construtor |
| `SpringAiAgentAdapter.java` | Usa `AgentBuilder` no construtor |

**Comportamento:** nenhuma alteração. Refatoração pura de setup.

---

## Fase 2 — Strategy Pattern

### Objetivo

Desacoplar a seleção de modelo de IA dos workers. Permitir troca de provider/modelo via configuração, sem alterar código dos agentes.

### Novos artefatos

**`AgentRole` (enum):** identifica o papel de cada agente no sistema.

```java
public enum AgentRole {
    SUPERVISOR,   // SpringAiAgentAdapter
    EXPERT,       // AgronomicExpertWorker
    REVIEWER      // ReviewerAgentWorker
}
```

**`AiModelStrategy` (interface):**

```java
public interface AiModelStrategy {
    String resolveModel(AgentRole role);
}
```

**`FixedModelStrategy`:** comportamento atual — modelos configurados via `application.yml`.

```yaml
safra:
  ai:
    model-strategy: fixed
    models:
      supervisor: gpt-4o-mini
      expert: gpt-4o
      reviewer: gpt-4o-mini
```

**`CostOptimizedStrategy`:** EXPERT usa modelo caro; SUPERVISOR e REVIEWER usam modelo barato.

### Integração com AgentBuilder

`AgentBuilder` passa a aceitar `AiModelStrategy`. O worker declara seu papel — a estratégia decide o modelo:

```java
new AgentBuilder(builder, modelStrategy)
    .role(AgentRole.EXPERT)
    .systemPrompt(SYSTEM_PROMPT)
    .tools(mcpToolCallbacks)
    .build();
```

### Estrutura de pacotes

```
ai/infrastructure/adapter/
    builder/
        AgentBuilder.java          (atualizado — aceita AiModelStrategy)
    strategy/
        AiModelStrategy.java       (novo — interface)
        AgentRole.java             (novo — enum)
        FixedModelStrategy.java    (novo)
        CostOptimizedStrategy.java (novo)
```

**Comportamento padrão:** idêntico ao atual — `FixedModelStrategy` ativa por default com os mesmos modelos.

---

## Fase 3 — Factory Method

### Objetivo

Desacoplar o Supervisor dos workers concretos. Permitir adicionar novos domínios de especialista sem modificar `SpringAiAgentAdapter`.

### Novos artefatos

**`SpecialistWorker` (interface):**

```java
public interface SpecialistWorker {
    String executeAnalysis(String input);
}
```

**`SpecialistWorkerFactory` (interface):**

```java
public interface SpecialistWorkerFactory {
    SpecialistWorker createFor(String domain);
}
```

**`DomainSpecialistWorkerFactory`:** implementação concreta que cria o worker correto por domínio.

```java
@Component
public class DomainSpecialistWorkerFactory implements SpecialistWorkerFactory {
    @Override
    public SpecialistWorker createFor(String domain) {
        return switch (domain) {
            case "soil" -> new AgronomicExpertWorker(agentBuilder, mcpToolCallbacks);
            // Extensões futuras sem tocar no Supervisor:
            // case "pest"       -> new PestDiagnosisWorker(...);
            // case "irrigation" -> new IrrigationWorker(...);
            default     -> new AgronomicExpertWorker(agentBuilder, mcpToolCallbacks);
        };
    }
}
```

**`AgronomicExpertWorker`:** passa a implementar `SpecialistWorker`.

**`SpringAiAgentAdapter`:** passa a depender de `SpecialistWorkerFactory` em vez do worker concreto.

```java
// Antes:
private final AgronomicExpertWorker expertWorker;

// Depois:
private final SpecialistWorkerFactory workerFactory;

// No pipeline técnico:
SpecialistWorker worker = workerFactory.createFor("soil");
String result = worker.executeAnalysis(userInput);
```

### Estrutura de pacotes final

```
ai/infrastructure/adapter/
    builder/
        AgentBuilder.java
    strategy/
        AiModelStrategy.java
        AgentRole.java
        FixedModelStrategy.java
        CostOptimizedStrategy.java
    factory/
        SpecialistWorker.java               (novo — interface)
        SpecialistWorkerFactory.java        (novo — interface)
        DomainSpecialistWorkerFactory.java  (novo)
    workers/
        AgronomicExpertWorker.java          (implementa SpecialistWorker)
        ReviewerAgentWorker.java            (sem mudança estrutural)
    SpringAiAgentAdapter.java               (depende de SpecialistWorkerFactory)
```

---

## Fluxo completo com os 3 patterns ativos

```
Request → SpringAiAgentAdapter
              │
              ├─ isSimpleConversation? → stream direto (sem mudança)
              │
              └─ workerFactory.createFor("soil")         ← Factory (Fase 3)
                    │
                    └─ new AgronomicExpertWorker(
                            agentBuilder                  ← Builder (Fase 1)
                              .role(AgentRole.EXPERT)     ← Strategy (Fase 2)
                              .tools(mcpCallbacks)
                              .build()
                       )
                    │
                    └─ worker.executeAnalysis(userInput)
                          │
                          └─ reviewerWorker.streamReview(result)
```

---

## Decisões de design

| Decisão | Justificativa |
|---|---|
| `AgentBuilder` é classe concreta (não interface) | É infraestrutura interna, não contrato de domínio. Não há múltiplas implementações previstas. |
| `AiModelStrategy` é interface | Múltiplas implementações desde o início (Fixed, CostOptimized). Ponto de extensão real. |
| `SpecialistWorker` é interface | Contrato entre Factory e Supervisor. Permite adicionar workers sem tocar no Supervisor. |
| `DomainSpecialistWorkerFactory` cria instâncias no método | Workers são stateless — criar por chamada é seguro e evita acoplamento de estado entre requests. |
| Seleção da estratégia via `application.yml` | Sem necessidade de recompilação para trocar estratégia de modelo. |

---

## O que não muda

- Nenhum comportamento de runtime é alterado nas fases 1 e 2
- O fluxo Expert → Reviewer permanece idêntico
- O `McpClientConfig` e as ferramentas MCP não são tocados
- A API HTTP (`AgentController`) não é alterada
