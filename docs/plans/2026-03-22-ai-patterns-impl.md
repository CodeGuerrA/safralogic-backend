# AI Patterns (Builder + Strategy + Factory) Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Refatorar o módulo de AI em 3 fases para eliminar boilerplate de setup de ChatClient, desacoplar seleção de modelos dos workers, e preparar o Supervisor para múltiplos domínios.

**Architecture:** Fase 1 cria `AgentBuilder` como wrapper fluente do `ChatClient.Builder`. Fase 2 adiciona `AiModelStrategy` (Strategy) para resolver modelo por papel do agente. Fase 3 adiciona `SpecialistWorkerFactory` (Factory) para desacoplar o Supervisor dos workers concretos.

**Tech Stack:** Spring AI 1.0.0-M6, Spring Boot, JUnit 5, Mockito

---

## FASE 1 — Builder Pattern

---

### Task 1: Criar AgentBuilder

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilder.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilderTest.java`

**Step 1: Criar o teste primeiro**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.builder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;

@ExtendWith(MockitoExtension.class)
class AgentBuilderTest {

    @Mock
    private ChatClient.Builder clientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ToolCallback toolCallback;

    @BeforeEach
    void setUp() {
        when(clientBuilder.defaultSystem(anyString())).thenReturn(clientBuilder);
        when(clientBuilder.defaultOptions(any())).thenReturn(clientBuilder);
        when(clientBuilder.defaultTools(anyList())).thenReturn(clientBuilder);
        when(clientBuilder.defaultTools(any(String[].class))).thenReturn(clientBuilder);
        when(clientBuilder.build()).thenReturn(chatClient);
    }

    @Test
    @DisplayName("Deve construir ChatClient com system prompt configurado")
    void should_build_chatclient_with_system_prompt() {
        ChatClient result = new AgentBuilder(clientBuilder)
                .systemPrompt("meu system prompt")
                .model("gpt-4o")
                .build();

        verify(clientBuilder).defaultSystem("meu system prompt");
        verify(clientBuilder).build();
        assertNotNull(result);
    }

    @Test
    @DisplayName("Deve registrar ferramentas quando lista não está vazia")
    void should_register_tools_when_list_is_not_empty() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .tools(List.of(toolCallback))
                .build();

        verify(clientBuilder).defaultTools(List.of(toolCallback));
    }

    @Test
    @DisplayName("Não deve registrar ferramentas quando lista está vazia")
    void should_not_register_tools_when_list_is_empty() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .tools(List.of())
                .build();

        verify(clientBuilder, never()).defaultTools(anyList());
    }

    @Test
    @DisplayName("Deve registrar function names quando fornecidos")
    void should_register_function_names_when_provided() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .functionNames("callExpert", "callReviewer")
                .build();

        verify(clientBuilder).defaultTools("callExpert", "callReviewer");
    }

    @Test
    @DisplayName("Não deve registrar function names quando array vazio")
    void should_not_register_function_names_when_array_is_empty() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .build();

        verify(clientBuilder, never()).defaultTools(any(String[].class));
    }
}
```

**Step 2: Rodar o teste e confirmar que falha**

```bash
./mvnw test -pl . -Dtest=AgentBuilderTest -q
```
Esperado: `COMPILATION ERROR — AgentBuilder não existe`

**Step 3: Criar a implementação**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.builder;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;

/**
 * Builder fluente para criação de ChatClient para agentes SafraLogic.
 * Centraliza defaults (temperature=0.0, OpenAiChatOptions) e elimina
 * boilerplate repetido nos workers.
 */
public class AgentBuilder {

    private final ChatClient.Builder clientBuilder;
    private String systemPrompt = "";
    private String model;
    private double temperature = 0.0;
    private List<ToolCallback> tools = new ArrayList<>();
    private String[] functionNames = new String[0];

    public AgentBuilder(ChatClient.Builder clientBuilder) {
        this.clientBuilder = clientBuilder;
    }

    public AgentBuilder systemPrompt(String prompt) {
        this.systemPrompt = prompt;
        return this;
    }

    public AgentBuilder model(String model) {
        this.model = model;
        return this;
    }

    public AgentBuilder temperature(double temperature) {
        this.temperature = temperature;
        return this;
    }

    public AgentBuilder tools(List<ToolCallback> tools) {
        this.tools = new ArrayList<>(tools);
        return this;
    }

    public AgentBuilder functionNames(String... names) {
        this.functionNames = names;
        return this;
    }

    public ChatClient build() {
        ChatClient.Builder configured = clientBuilder
                .defaultSystem(systemPrompt)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(model)
                        .temperature(temperature)
                        .build());

        if (!tools.isEmpty()) {
            configured = configured.defaultTools(tools);
        }
        if (functionNames.length > 0) {
            configured = configured.defaultTools(functionNames);
        }

        return configured.build();
    }
}
```

**Step 4: Rodar o teste e confirmar que passa**

```bash
./mvnw test -pl . -Dtest=AgentBuilderTest -q
```
Esperado: `BUILD SUCCESS — 5 tests passed`

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilder.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilderTest.java
git commit -m "feat(ai): add AgentBuilder to centralize ChatClient setup"
```

---

### Task 2: Refatorar workers para usar AgentBuilder

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/ReviewerAgentWorker.java`

**Step 1: Atualizar AgronomicExpertWorker**

Substituir o construtor atual:

```java
// REMOVER (construtor atual):
public AgronomicExpertWorker(ChatClient.Builder builder, List<ToolCallback> mcpToolCallbacks) {
    log.info("Inicializando AgronomicExpertWorker com {} ferramentas MCP", mcpToolCallbacks.size());
    this.chatClient = builder
        .defaultSystem(SYSTEM_PROMPT)
        .defaultOptions(OpenAiChatOptions.builder()
            .model("gpt-4o")
            .temperature(0.0)
            .build())
        .defaultTools(mcpToolCallbacks)
        .build();
}
```

```java
// SUBSTITUIR POR:
public AgronomicExpertWorker(ChatClient.Builder builder, List<ToolCallback> mcpToolCallbacks) {
    log.info("Inicializando AgronomicExpertWorker com {} ferramentas MCP", mcpToolCallbacks.size());
    this.chatClient = new AgentBuilder(builder)
            .systemPrompt(SYSTEM_PROMPT)
            .model("gpt-4o")
            .tools(mcpToolCallbacks)
            .build();
}
```

Remover o import não mais necessário:
```java
// REMOVER:
import org.springframework.ai.openai.OpenAiChatOptions;
```

**Step 2: Atualizar ReviewerAgentWorker**

Substituir o construtor atual:

```java
// REMOVER (construtor atual):
public ReviewerAgentWorker(ChatClient.Builder builder) {
    log.info("Inicializando ReviewerAgentWorker");
    this.chatClient = builder
        .defaultSystem(SYSTEM_PROMPT)
        .defaultOptions(OpenAiChatOptions.builder()
            .model("gpt-4o-mini")
            .temperature(0.0)
            .build())
        .build();
}
```

```java
// SUBSTITUIR POR:
public ReviewerAgentWorker(ChatClient.Builder builder) {
    log.info("Inicializando ReviewerAgentWorker");
    this.chatClient = new AgentBuilder(builder)
            .systemPrompt(SYSTEM_PROMPT)
            .model("gpt-4o-mini")
            .build();
}
```

Remover o import não mais necessário:
```java
// REMOVER de ReviewerAgentWorker:
import org.springframework.ai.openai.OpenAiChatOptions;
```

**Step 3: Compilar e rodar todos os testes**

```bash
./mvnw test -q
```
Esperado: `BUILD SUCCESS` — sem regressões (comportamento idêntico ao anterior)

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/
git commit -m "refactor(ai): use AgentBuilder in AgronomicExpertWorker and ReviewerAgentWorker"
```

---

### Task 3: Refatorar SpringAiAgentAdapter para usar AgentBuilder

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java`

**Step 1: Atualizar o construtor do SpringAiAgentAdapter**

Substituir o bloco de criação do `chatClient` no construtor:

```java
// REMOVER:
this.chatClient = builder
        .defaultSystem(SYSTEM_PROMPT)
        .defaultOptions(OpenAiChatOptions.builder()
                .model("gpt-4o-mini")
                .temperature(0.0)
                .build())
        .defaultTools("callAgronomicExpert", "callReviewerAgent")
        .build();
```

```java
// SUBSTITUIR POR:
this.chatClient = new AgentBuilder(builder)
        .systemPrompt(SYSTEM_PROMPT)
        .model("gpt-4o-mini")
        .functionNames("callAgronomicExpert", "callReviewerAgent")
        .build();
```

Remover o import não mais necessário:
```java
// REMOVER:
import org.springframework.ai.openai.OpenAiChatOptions;
```

Adicionar o import do AgentBuilder:
```java
import com.safralogic.backend.modules.ai.infrastructure.adapter.builder.AgentBuilder;
```

**Step 2: Compilar e rodar todos os testes**

```bash
./mvnw test -q
```
Esperado: `BUILD SUCCESS`

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java
git commit -m "refactor(ai): use AgentBuilder in SpringAiAgentAdapter"
```

---

## FASE 2 — Strategy Pattern

---

### Task 4: Criar AgentRole e AiModelStrategy

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/AgentRole.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/AiModelStrategy.java`

**Step 1: Criar AgentRole enum**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

/**
 * Identifica o papel de cada agente no sistema SafraLogic.
 * Usado pela AiModelStrategy para resolver o modelo de IA adequado por papel.
 */
public enum AgentRole {
    SUPERVISOR,
    EXPERT,
    REVIEWER
}
```

**Step 2: Criar AiModelStrategy interface**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

/**
 * Contrato para estratégias de seleção de modelo de IA.
 * Permite trocar dinamicamente o modelo/provider por papel do agente
 * sem alterar o código dos workers.
 */
public interface AiModelStrategy {
    String resolveModel(AgentRole role);
}
```

**Step 3: Compilar**

```bash
./mvnw compile -q
```
Esperado: `BUILD SUCCESS`

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/
git commit -m "feat(ai): add AgentRole enum and AiModelStrategy interface"
```

---

### Task 5: Criar AiModelProperties e FixedModelStrategy

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/AiModelProperties.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/FixedModelStrategy.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/FixedModelStrategyTest.java`
- Modify: `src/main/resources/application.properties`

**Step 1: Criar o teste primeiro**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FixedModelStrategyTest {

    private FixedModelStrategy strategy;

    @BeforeEach
    void setUp() {
        AiModelProperties properties = new AiModelProperties(
                "fixed",
                new AiModelProperties.Models("gpt-4o-mini", "gpt-4o", "gpt-4o-mini"));
        strategy = new FixedModelStrategy(properties);
    }

    @Test
    @DisplayName("Deve retornar modelo configurado para SUPERVISOR")
    void should_return_configured_model_for_supervisor() {
        assertEquals("gpt-4o-mini", strategy.resolveModel(AgentRole.SUPERVISOR));
    }

    @Test
    @DisplayName("Deve retornar modelo configurado para EXPERT")
    void should_return_configured_model_for_expert() {
        assertEquals("gpt-4o", strategy.resolveModel(AgentRole.EXPERT));
    }

    @Test
    @DisplayName("Deve retornar modelo configurado para REVIEWER")
    void should_return_configured_model_for_reviewer() {
        assertEquals("gpt-4o-mini", strategy.resolveModel(AgentRole.REVIEWER));
    }
}
```

**Step 2: Rodar o teste e confirmar que falha**

```bash
./mvnw test -pl . -Dtest=FixedModelStrategyTest -q
```
Esperado: `COMPILATION ERROR — FixedModelStrategy / AiModelProperties não existem`

**Step 3: Criar AiModelProperties**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de configuração dos modelos de IA por papel do agente.
 * Registrada automaticamente via @ConfigurationPropertiesScan na aplicação.
 */
@ConfigurationProperties(prefix = "safra.ai")
public record AiModelProperties(
        String modelStrategy,
        Models models) {

    public record Models(
            String supervisor,
            String expert,
            String reviewer) {
    }
}
```

**Step 4: Criar FixedModelStrategy**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Estratégia de modelo fixo: cada papel do agente usa o modelo
 * configurado em safra.ai.models.* no application.properties.
 * Ativa por padrão quando safra.ai.model-strategy=fixed (ou não configurado).
 */
@Component
@ConditionalOnProperty(name = "safra.ai.model-strategy", havingValue = "fixed", matchIfMissing = true)
public class FixedModelStrategy implements AiModelStrategy {

    private final AiModelProperties properties;

    public FixedModelStrategy(AiModelProperties properties) {
        this.properties = properties;
    }

    @Override
    public String resolveModel(AgentRole role) {
        return switch (role) {
            case SUPERVISOR -> properties.models().supervisor();
            case EXPERT     -> properties.models().expert();
            case REVIEWER   -> properties.models().reviewer();
        };
    }
}
```

**Step 5: Adicionar propriedades no application.properties**

Adicionar ao final de `src/main/resources/application.properties`:

```properties
# AI Model Strategy
safra.ai.model-strategy=fixed
safra.ai.models.supervisor=gpt-4o-mini
safra.ai.models.expert=gpt-4o
safra.ai.models.reviewer=gpt-4o-mini
```

**Step 6: Rodar o teste**

```bash
./mvnw test -pl . -Dtest=FixedModelStrategyTest -q
```
Esperado: `BUILD SUCCESS — 3 tests passed`

**Step 7: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/AiModelProperties.java \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/FixedModelStrategy.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/FixedModelStrategyTest.java \
        src/main/resources/application.properties
git commit -m "feat(ai): add AiModelProperties and FixedModelStrategy"
```

---

### Task 6: Criar CostOptimizedStrategy

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/CostOptimizedStrategy.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/CostOptimizedStrategyTest.java`

**Step 1: Criar o teste primeiro**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CostOptimizedStrategyTest {

    private CostOptimizedStrategy strategy;

    @BeforeEach
    void setUp() {
        AiModelProperties properties = new AiModelProperties(
                "cost-optimized",
                new AiModelProperties.Models("gpt-4o-mini", "gpt-4o", "gpt-4o-mini"));
        strategy = new CostOptimizedStrategy(properties);
    }

    @Test
    @DisplayName("Deve retornar modelo caro para EXPERT")
    void should_return_expensive_model_for_expert() {
        assertEquals("gpt-4o", strategy.resolveModel(AgentRole.EXPERT));
    }

    @Test
    @DisplayName("Deve retornar modelo barato para SUPERVISOR")
    void should_return_cheap_model_for_supervisor() {
        assertEquals("gpt-4o-mini", strategy.resolveModel(AgentRole.SUPERVISOR));
    }

    @Test
    @DisplayName("Deve retornar modelo barato para REVIEWER")
    void should_return_cheap_model_for_reviewer() {
        assertEquals("gpt-4o-mini", strategy.resolveModel(AgentRole.REVIEWER));
    }
}
```

**Step 2: Rodar o teste e confirmar que falha**

```bash
./mvnw test -pl . -Dtest=CostOptimizedStrategyTest -q
```
Esperado: `COMPILATION ERROR`

**Step 3: Criar CostOptimizedStrategy**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Estratégia de otimização de custo: EXPERT usa modelo mais capaz (caro);
 * SUPERVISOR e REVIEWER usam modelo mais barato pois realizam tarefas
 * de roteamento e formatação, não análise técnica pesada.
 * Ativa quando safra.ai.model-strategy=cost-optimized.
 */
@Component
@ConditionalOnProperty(name = "safra.ai.model-strategy", havingValue = "cost-optimized")
public class CostOptimizedStrategy implements AiModelStrategy {

    private final AiModelProperties properties;

    public CostOptimizedStrategy(AiModelProperties properties) {
        this.properties = properties;
    }

    @Override
    public String resolveModel(AgentRole role) {
        return switch (role) {
            case EXPERT                  -> properties.models().expert();
            case SUPERVISOR, REVIEWER    -> properties.models().supervisor();
        };
    }
}
```

**Step 4: Rodar o teste**

```bash
./mvnw test -pl . -Dtest=CostOptimizedStrategyTest -q
```
Esperado: `BUILD SUCCESS — 3 tests passed`

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/CostOptimizedStrategy.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/strategy/CostOptimizedStrategyTest.java
git commit -m "feat(ai): add CostOptimizedStrategy"
```

---

### Task 7: Integrar Strategy no AgentBuilder e atualizar workers

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilder.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/ReviewerAgentWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java`
- Modify: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilderTest.java`

**Step 1: Atualizar AgentBuilder**

Adicionar campos `modelStrategy` e `role` e atualizar `build()`:

```java
// Adicionar imports:
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AiModelStrategy;
```

```java
// Adicionar campos após os existentes:
private AiModelStrategy modelStrategy;
private AgentRole role;
```

```java
// Adicionar métodos fluentes:
public AgentBuilder strategy(AiModelStrategy strategy) {
    this.modelStrategy = strategy;
    return this;
}

public AgentBuilder role(AgentRole role) {
    this.role = role;
    return this;
}
```

```java
// Atualizar o método build() — substituir a linha de model:
public ChatClient build() {
    String resolvedModel = (modelStrategy != null && role != null)
            ? modelStrategy.resolveModel(role)
            : model;

    ChatClient.Builder configured = clientBuilder
            .defaultSystem(systemPrompt)
            .defaultOptions(OpenAiChatOptions.builder()
                    .model(resolvedModel)
                    .temperature(temperature)
                    .build());

    if (!tools.isEmpty()) {
        configured = configured.defaultTools(tools);
    }
    if (functionNames.length > 0) {
        configured = configured.defaultTools(functionNames);
    }

    return configured.build();
}
```

**Step 2: Adicionar testes de Strategy no AgentBuilderTest**

Adicionar ao final de `AgentBuilderTest`:

```java
@Mock
private AiModelStrategy modelStrategy;

@Test
@DisplayName("Deve usar modelo resolvido pela strategy quando strategy e role configurados")
void should_use_strategy_model_when_strategy_and_role_set() {
    when(modelStrategy.resolveModel(AgentRole.EXPERT)).thenReturn("gpt-4o");

    new AgentBuilder(clientBuilder)
            .strategy(modelStrategy)
            .role(AgentRole.EXPERT)
            .build();

    verify(modelStrategy).resolveModel(AgentRole.EXPERT);
    verify(clientBuilder).defaultOptions(any());
}

@Test
@DisplayName("Deve usar model() quando strategy não configurada")
void should_use_explicit_model_when_no_strategy() {
    new AgentBuilder(clientBuilder)
            .model("gpt-4o-mini")
            .build();

    verify(clientBuilder).defaultOptions(any());
    verifyNoInteractions(modelStrategy);
}
```

**Step 3: Atualizar AgronomicExpertWorker para usar role**

Adicionar `AiModelStrategy` ao construtor e atualizar setup do `chatClient`:

```java
// Adicionar import:
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AiModelStrategy;
```

```java
// Adicionar campo:
private final ChatClient chatClient;
// (já existe)
```

```java
// Substituir construtor:
public AgronomicExpertWorker(ChatClient.Builder builder,
                              List<ToolCallback> mcpToolCallbacks,
                              AiModelStrategy modelStrategy) {
    log.info("Inicializando AgronomicExpertWorker com {} ferramentas MCP", mcpToolCallbacks.size());
    this.chatClient = new AgentBuilder(builder)
            .systemPrompt(SYSTEM_PROMPT)
            .strategy(modelStrategy)
            .role(AgentRole.EXPERT)
            .tools(mcpToolCallbacks)
            .build();
}
```

**Step 4: Atualizar ReviewerAgentWorker para usar role**

```java
// Adicionar imports:
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AiModelStrategy;
```

```java
// Substituir construtor:
public ReviewerAgentWorker(ChatClient.Builder builder, AiModelStrategy modelStrategy) {
    log.info("Inicializando ReviewerAgentWorker");
    this.chatClient = new AgentBuilder(builder)
            .systemPrompt(SYSTEM_PROMPT)
            .strategy(modelStrategy)
            .role(AgentRole.REVIEWER)
            .build();
}
```

**Step 5: Atualizar SpringAiAgentAdapter para usar role**

```java
// Adicionar imports:
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AiModelStrategy;
```

```java
// Atualizar construtor (adicionar AiModelStrategy como parâmetro):
public SpringAiAgentAdapter(ChatClient.Builder builder,
        AgronomicExpertWorker expertWorker,
        ReviewerAgentWorker reviewerWorker,
        ObjectMapper mapper,
        AiModelStrategy modelStrategy) {
    this.chatClient = new AgentBuilder(builder)
            .systemPrompt(SYSTEM_PROMPT)
            .strategy(modelStrategy)
            .role(AgentRole.SUPERVISOR)
            .functionNames("callAgronomicExpert", "callReviewerAgent")
            .build();
    this.expertWorker = expertWorker;
    this.reviewerWorker = reviewerWorker;
    this.mapper = mapper;
    log.info("SpringAiAgentAdapter (Supervisor) inicializado com ferramentas de roteamento conectadas.");
}
```

**Step 6: Compilar e rodar todos os testes**

```bash
./mvnw test -q
```
Esperado: `BUILD SUCCESS`

**Step 7: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilder.java \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/ \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/builder/AgentBuilderTest.java
git commit -m "feat(ai): integrate AiModelStrategy into AgentBuilder and update all workers"
```

---

## FASE 3 — Factory Method

---

### Task 8: Criar SpecialistWorker e SpecialistWorkerFactory

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/SpecialistWorker.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/SpecialistWorkerFactory.java`

**Step 1: Criar SpecialistWorker interface**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.factory;

/**
 * Contrato para todos os workers especialistas do sistema SafraLogic.
 * Permite ao Supervisor (SpringAiAgentAdapter) disparar análises técnicas
 * sem conhecer o tipo concreto do worker.
 */
public interface SpecialistWorker {
    String executeAnalysis(String input);
}
```

**Step 2: Criar SpecialistWorkerFactory interface**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.factory;

/**
 * Fábrica de workers especialistas.
 * Cria o worker correto baseado no domínio da tarefa,
 * desacoplando o Supervisor dos tipos concretos.
 */
public interface SpecialistWorkerFactory {
    SpecialistWorker createFor(String domain);
}
```

**Step 3: Compilar**

```bash
./mvnw compile -q
```
Esperado: `BUILD SUCCESS`

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/
git commit -m "feat(ai): add SpecialistWorker and SpecialistWorkerFactory interfaces"
```

---

### Task 9: Implementar AgronomicExpertWorker como SpecialistWorker e criar DomainSpecialistWorkerFactory

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/DomainSpecialistWorkerFactory.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/DomainSpecialistWorkerFactoryTest.java`

**Step 1: Criar o teste primeiro**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.factory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.AgronomicExpertWorker;

@ExtendWith(MockitoExtension.class)
class DomainSpecialistWorkerFactoryTest {

    @Mock
    private AgronomicExpertWorker agronomicExpertWorker;

    @InjectMocks
    private DomainSpecialistWorkerFactory factory;

    @Test
    @DisplayName("Deve retornar AgronomicExpertWorker para domínio 'soil'")
    void should_return_agronomic_expert_for_soil_domain() {
        SpecialistWorker result = factory.createFor("soil");
        assertNotNull(result);
        assertSame(agronomicExpertWorker, result);
    }

    @Test
    @DisplayName("Deve retornar AgronomicExpertWorker como default para domínio desconhecido")
    void should_return_agronomic_expert_as_default_for_unknown_domain() {
        SpecialistWorker result = factory.createFor("unknown-domain");
        assertNotNull(result);
        assertSame(agronomicExpertWorker, result);
    }
}
```

**Step 2: Rodar o teste e confirmar que falha**

```bash
./mvnw test -pl . -Dtest=DomainSpecialistWorkerFactoryTest -q
```
Esperado: `COMPILATION ERROR — DomainSpecialistWorkerFactory não existe`

**Step 3: Fazer AgronomicExpertWorker implementar SpecialistWorker**

Atualizar declaração da classe e renomear o método público:

```java
// Adicionar import:
import com.safralogic.backend.modules.ai.infrastructure.adapter.factory.SpecialistWorker;
```

```java
// Alterar declaração:
public class AgronomicExpertWorker implements SpecialistWorker {
```

```java
// Renomear executeExpertAnalysis para executeAnalysis (implementação da interface):
@Override
public String executeAnalysis(String contextData) {
    log.info("AgronomicExpertWorker iniciado para contexto: {}", contextData);
    try {
        return chatClient.prompt()
                .user(contextData)
                .call()
                .content();
    } catch (Exception e) {
        log.error("Erro no AgronomicExpertWorker: {}", e.getMessage(), e);
        throw new AiIntegrationException("Falha na execução da análise agronômica especializada.", e);
    }
}
```

**Step 4: Criar DomainSpecialistWorkerFactory**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.factory;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.AgronomicExpertWorker;

/**
 * Implementação da fábrica de workers especialistas por domínio.
 * Routing atual: "soil" → AgronomicExpertWorker (padrão para qualquer domínio).
 * Para adicionar novo domínio: criar novo worker que implemente SpecialistWorker,
 * injetá-lo aqui, e adicionar o case no switch.
 */
@Component
public class DomainSpecialistWorkerFactory implements SpecialistWorkerFactory {

    private final AgronomicExpertWorker agronomicExpertWorker;

    public DomainSpecialistWorkerFactory(AgronomicExpertWorker agronomicExpertWorker) {
        this.agronomicExpertWorker = agronomicExpertWorker;
    }

    @Override
    public SpecialistWorker createFor(String domain) {
        return switch (domain) {
            case "soil" -> agronomicExpertWorker;
            // Novos domínios aqui — sem tocar no Supervisor:
            // case "pest"       -> pestDiagnosisWorker;
            // case "irrigation" -> irrigationWorker;
            default     -> agronomicExpertWorker;
        };
    }
}
```

**Step 5: Rodar o teste**

```bash
./mvnw test -pl . -Dtest=DomainSpecialistWorkerFactoryTest -q
```
Esperado: `BUILD SUCCESS — 2 tests passed`

**Step 6: Rodar todos os testes**

```bash
./mvnw test -q
```
Esperado: `BUILD SUCCESS` (pode haver falha de compilação no Supervisor na próxima task — aceitar por agora)

**Step 7: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/DomainSpecialistWorkerFactory.java \
        src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/factory/DomainSpecialistWorkerFactoryTest.java
git commit -m "feat(ai): AgronomicExpertWorker implements SpecialistWorker; add DomainSpecialistWorkerFactory"
```

---

### Task 10: Atualizar SpringAiAgentAdapter para usar SpecialistWorkerFactory

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java`

**Step 1: Substituir dependência direta do worker pela factory**

```java
// Adicionar import:
import com.safralogic.backend.modules.ai.infrastructure.adapter.factory.SpecialistWorker;
import com.safralogic.backend.modules.ai.infrastructure.adapter.factory.SpecialistWorkerFactory;
```

```java
// Remover import:
// import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.AgronomicExpertWorker;
```

```java
// Substituir campo:
// REMOVER:
private final AgronomicExpertWorker expertWorker;

// ADICIONAR:
private final SpecialistWorkerFactory workerFactory;
```

```java
// Atualizar construtor (substituir AgronomicExpertWorker por SpecialistWorkerFactory):
public SpringAiAgentAdapter(ChatClient.Builder builder,
        SpecialistWorkerFactory workerFactory,
        ReviewerAgentWorker reviewerWorker,
        ObjectMapper mapper,
        AiModelStrategy modelStrategy) {
    this.chatClient = new AgentBuilder(builder)
            .systemPrompt(SYSTEM_PROMPT)
            .strategy(modelStrategy)
            .role(AgentRole.SUPERVISOR)
            .functionNames("callAgronomicExpert", "callReviewerAgent")
            .build();
    this.workerFactory = workerFactory;
    this.reviewerWorker = reviewerWorker;
    this.mapper = mapper;
    log.info("SpringAiAgentAdapter (Supervisor) inicializado com ferramentas de roteamento conectadas.");
}
```

**Step 2: Atualizar sendPromptStreaming para usar a factory**

Substituir a chamada ao worker no pipeline técnico:

```java
// REMOVER:
Mono.fromCallable(() -> expertWorker.executeExpertAnalysis(userInput))

// SUBSTITUIR POR:
Mono.fromCallable(() -> workerFactory.createFor("soil").executeAnalysis(userInput))
```

**Step 3: Compilar e rodar todos os testes**

```bash
./mvnw test -q
```
Esperado: `BUILD SUCCESS`

**Step 4: Commit final**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java
git commit -m "refactor(ai): SpringAiAgentAdapter uses SpecialistWorkerFactory (Factory Pattern)"
```

---

## Checklist final

Após todas as tasks:

```bash
./mvnw test -q
```

Verificar que:
- [ ] `AgentBuilderTest` — 7 testes passando
- [ ] `FixedModelStrategyTest` — 3 testes passando
- [ ] `CostOptimizedStrategyTest` — 3 testes passando
- [ ] `DomainSpecialistWorkerFactoryTest` — 2 testes passando
- [ ] Todos os outros testes do projeto passando (sem regressões)
- [ ] `OpenAiChatOptions` removido dos workers (só existe no `AgentBuilder`)
- [ ] `SpringAiAgentAdapter` não importa mais `AgronomicExpertWorker`
