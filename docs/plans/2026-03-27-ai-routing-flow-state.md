# AI Routing — Stateful Flow State Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Corrigir a perda de contexto no fluxo de cadastro de produtor adicionando um `FlowStateService` que rastreia se um usuário está em cadastro ativo, permitindo que perguntas off-topic sejam respondidas sem quebrar o fluxo.

**Architecture:** `FlowStateService` mantém um `ConcurrentHashMap<userId, Instant>` (TTL 30min) que indica se há um cadastro em andamento. `AiService` consulta esse estado antes de chamar o router. `RouterWorker` ganha um segundo método `classifyWithContext()` com prompt de 3 categorias para classificar mensagens durante fluxo ativo.

**Tech Stack:** Java 21, Spring Boot 3.5.8, Spring AI 1.1.3, Project Reactor, JUnit 5, Mockito, reactor-test

---

## Task 1: Criar enum RouteDecision

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouteDecision.java`

**Step 1: Criar o enum**

```java
package com.safralogic.backend.modules.ai.application.worker;

public enum RouteDecision {
    PRODUCER_REGISTRATION,
    REGISTRATION_DATA,
    GENERAL
}
```

**Step 2: Criar enum FlowState no mesmo passo**

- Create: `src/main/java/com/safralogic/backend/modules/ai/application/worker/FlowState.java`

```java
package com.safralogic.backend.modules.ai.application.worker;

public enum FlowState {
    NONE,
    REGISTRATION_ACTIVE
}
```

**Step 3: Compilar para verificar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/RouteDecision.java \
        src/main/java/com/safralogic/backend/modules/ai/application/worker/FlowState.java
git commit -m "feat(ai): add RouteDecision and FlowState enums"
```

---

## Task 2: Criar FlowStateService (TDD)

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/service/FlowStateService.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/service/FlowStateServiceTest.java`

**Step 1: Escrever os testes**

```java
package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.FlowState;

class FlowStateServiceTest {

    private FlowStateService flowStateService;

    @BeforeEach
    void setUp() {
        flowStateService = new FlowStateService();
    }

    @Test
    @DisplayName("Deve retornar NONE para userId sem fluxo ativo")
    void should_return_none_for_new_user() {
        assertThat(flowStateService.getFlow("user-novo")).isEqualTo(FlowState.NONE);
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_ACTIVE após setFlow")
    void should_return_registration_active_after_set() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);

        assertThat(flowStateService.getFlow("user-1")).isEqualTo(FlowState.REGISTRATION_ACTIVE);
    }

    @Test
    @DisplayName("Deve retornar NONE após clearFlow")
    void should_return_none_after_clear() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);
        flowStateService.clearFlow("user-1");

        assertThat(flowStateService.getFlow("user-1")).isEqualTo(FlowState.NONE);
    }

    @Test
    @DisplayName("Deve isolar estado por userId")
    void should_isolate_state_per_user() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);

        assertThat(flowStateService.getFlow("user-2")).isEqualTo(FlowState.NONE);
    }

    @Test
    @DisplayName("Deve remover fluxo ao setar NONE")
    void should_remove_flow_when_set_to_none() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);
        flowStateService.setFlow("user-1", FlowState.NONE);

        assertThat(flowStateService.getFlow("user-1")).isEqualTo(FlowState.NONE);
    }
}
```

**Step 2: Rodar testes para confirmar que falham**

```bash
./mvnw test -pl . -Dtest=FlowStateServiceTest -q 2>&1 | tail -5
```
Expected: COMPILATION ERROR (FlowStateService não existe)

**Step 3: Implementar FlowStateService**

```java
package com.safralogic.backend.modules.ai.application.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.FlowState;

@Service
public class FlowStateService {

    private static final Duration TTL = Duration.ofMinutes(30);

    private final Map<String, Instant> activeFlows = new ConcurrentHashMap<>();

    public FlowState getFlow(String userId) {
        Instant expiry = activeFlows.get(userId);
        if (expiry == null || Instant.now().isAfter(expiry)) {
            activeFlows.remove(userId);
            return FlowState.NONE;
        }
        return FlowState.REGISTRATION_ACTIVE;
    }

    public void setFlow(String userId, FlowState state) {
        if (state == FlowState.NONE) {
            activeFlows.remove(userId);
        } else {
            activeFlows.put(userId, Instant.now().plus(TTL));
        }
    }

    public void clearFlow(String userId) {
        activeFlows.remove(userId);
    }
}
```

**Step 4: Rodar testes para confirmar que passam**

```bash
./mvnw test -pl . -Dtest=FlowStateServiceTest -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, Tests run: 5, Failures: 0

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/service/FlowStateService.java \
        src/test/java/com/safralogic/backend/modules/ai/application/service/FlowStateServiceTest.java
git commit -m "feat(ai): add FlowStateService with TTL-based registration flow tracking"
```

---

## Task 3: Expandir RouterWorker com classifyWithContext() (TDD)

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouterWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`
- Modify: `src/test/java/com/safralogic/backend/modules/ai/application/worker/RouterWorkerTest.java`

**Step 1: Adicionar testes para classifyWithContext() em RouterWorkerTest**

Abrir `src/test/java/com/safralogic/backend/modules/ai/application/worker/RouterWorkerTest.java` e substituir o conteúdo completo:

```java
package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class RouterWorkerTest {

    @Mock private ChatClient routerAgent;
    @Mock private ChatClient routerContextAgent;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private RouterWorker routerWorker;

    @BeforeEach
    void setUp() {
        routerWorker = new RouterWorker(routerAgent, routerContextAgent);
    }

    // --- isProducerRegistration (comportamento existente) ---

    @Test
    @DisplayName("Deve retornar true quando classificação é PRODUCER_REGISTRATION")
    void should_return_true_when_producer_registration() {
        when(routerAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("PRODUCER_REGISTRATION"));

        StepVerifier.create(routerWorker.isProducerRegistration("Quero criar um produtor"))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar false quando classificação é GENERAL")
    void should_return_false_when_general() {
        when(routerAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("GENERAL"));

        StepVerifier.create(routerWorker.isProducerRegistration("Como está o clima?"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar false quando routerAgent falha")
    void should_return_false_on_error() {
        when(routerAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.error(new RuntimeException("timeout")));

        StepVerifier.create(routerWorker.isProducerRegistration("qualquer coisa"))
                .expectNext(false)
                .verifyComplete();
    }

    // --- classifyWithContext (novo) ---

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA para email durante fluxo ativo")
    void should_return_registration_data_for_email() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("REGISTRATION_DATA"));

        StepVerifier.create(routerWorker.classifyWithContext("guilherme@gmail.com"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA para telefone durante fluxo ativo")
    void should_return_registration_data_for_phone() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("REGISTRATION_DATA"));

        StepVerifier.create(routerWorker.classifyWithContext("11999998888"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA para CPF durante fluxo ativo")
    void should_return_registration_data_for_cpf() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("REGISTRATION_DATA"));

        StepVerifier.create(routerWorker.classifyWithContext("12345678909"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar GENERAL para pergunta agrônomica durante fluxo ativo")
    void should_return_general_for_agronomic_question() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("GENERAL"));

        StepVerifier.create(routerWorker.classifyWithContext("o que é ferrugem asiática?"))
                .expectNext(RouteDecision.GENERAL)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA quando routerContextAgent falha (fallback seguro)")
    void should_return_registration_data_on_context_error() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.error(new RuntimeException("timeout")));

        StepVerifier.create(routerWorker.classifyWithContext("qualquer coisa"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar PRODUCER_REGISTRATION quando classificado como tal durante fluxo ativo")
    void should_return_producer_registration_during_active_flow() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("PRODUCER_REGISTRATION"));

        StepVerifier.create(routerWorker.classifyWithContext("quero cadastrar outro produtor"))
                .expectNext(RouteDecision.PRODUCER_REGISTRATION)
                .verifyComplete();
    }
}
```

**Step 2: Rodar testes para confirmar que falham**

```bash
./mvnw test -pl . -Dtest=RouterWorkerTest -q 2>&1 | tail -10
```
Expected: COMPILATION ERROR (RouterWorker não tem construtor com 2 args nem classifyWithContext)

**Step 3: Adicionar bean routerContextAgent em AiConfig**

Abrir `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java` e adicionar o bean após o bean `routerAgent` existente (linha ~45):

```java
@Bean
public ChatClient routerContextAgent(ChatClient.Builder builder) {
    return builder
            .defaultSystem("""
                        You are a message classifier. The user is currently in a producer registration flow.
                        Classify the user message into exactly one category.
                        Reply with ONLY the category name, nothing else.

                        Categories:
                        - REGISTRATION_DATA: message contains data being provided for the registration
                          (name, email address, phone number, CPF, CNPJ, document numbers,
                          confirmations like "yes", "correct", "ok", "sim", "confirmo")
                        - PRODUCER_REGISTRATION: user explicitly asks to register or add a new producer/farmer
                        - GENERAL: clearly off-topic (agronomic question, soil analysis, weather,
                          prices, unrelated conversation)
                    """)
            .build();
}
```

**Step 4: Modificar RouterWorker**

Substituir o conteúdo completo de `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouterWorker.java`:

```java
package com.safralogic.backend.modules.ai.application.worker;

import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;

@Component
public class RouterWorker {

    private final ChatClient routerAgent;
    private final ChatClient routerContextAgent;

    public RouterWorker(
            @Qualifier("routerAgent") ChatClient routerAgent,
            @Qualifier("routerContextAgent") ChatClient routerContextAgent) {
        this.routerAgent = routerAgent;
        this.routerContextAgent = routerContextAgent;
    }

    public Mono<Boolean> isProducerRegistration(String message) {
        return routerAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> classification.trim().toUpperCase().contains("PRODUCER_REGISTRATION"))
                .onErrorReturn(false);
    }

    public Mono<RouteDecision> classifyWithContext(String message) {
        return routerContextAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> {
                    String trimmed = classification.trim().toUpperCase();
                    if (trimmed.contains("PRODUCER_REGISTRATION")) return RouteDecision.PRODUCER_REGISTRATION;
                    if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
                    return RouteDecision.REGISTRATION_DATA;
                })
                .onErrorReturn(RouteDecision.REGISTRATION_DATA);
    }
}
```

**Step 5: Rodar testes para confirmar que passam**

```bash
./mvnw test -pl . -Dtest=RouterWorkerTest -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, Tests run: 9, Failures: 0

**Step 6: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/RouterWorker.java \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java \
        src/test/java/com/safralogic/backend/modules/ai/application/worker/RouterWorkerTest.java
git commit -m "feat(ai): add context-aware routing with classifyWithContext and routerContextAgent bean"
```

---

## Task 4: Modificar ProducerCreationWorker para detectar conclusão (TDD)

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/ProducerCreationWorker.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/worker/ProducerCreationWorkerTest.java`

**Step 1: Escrever os testes**

```java
package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class ProducerCreationWorkerTest {

    @Mock private ChatClient toolsAgent;
    @Mock private FlowStateService flowStateService;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private ProducerCreationWorker worker;

    @BeforeEach
    void setUp() {
        worker = new ProducerCreationWorker(toolsAgent, flowStateService);
    }

    @Test
    @DisplayName("Deve propagar chunks da resposta normalmente")
    void should_stream_response_chunks() {
        when(toolsAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.advisors(any())).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("Qual é o e-mail?"));

        StepVerifier.create(worker.guide("nome do produtor", "user-1"))
                .expectNext("Qual é o e-mail?")
                .verifyComplete();

        verify(flowStateService, never()).clearFlow(any());
    }

    @Test
    @DisplayName("Deve limpar fluxo quando resposta contém 'cadastrado com sucesso'")
    void should_clear_flow_on_success_message() {
        when(toolsAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.advisors(any())).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(
                Flux.just("✅ Produtor João", " cadastrado com sucesso!"));

        StepVerifier.create(worker.guide("12345678909", "user-1"))
                .expectNext("✅ Produtor João")
                .expectNext(" cadastrado com sucesso!")
                .verifyComplete();

        verify(flowStateService).clearFlow("user-1");
    }
}
```

**Step 2: Rodar testes para confirmar que falham**

```bash
./mvnw test -pl . -Dtest=ProducerCreationWorkerTest -q 2>&1 | tail -10
```
Expected: COMPILATION ERROR (ProducerCreationWorker não aceita FlowStateService no construtor)

**Step 3: Modificar ProducerCreationWorker**

Substituir o conteúdo completo de `src/main/java/com/safralogic/backend/modules/ai/application/worker/ProducerCreationWorker.java`:

```java
package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;

import reactor.core.publisher.Flux;

@Component
public class ProducerCreationWorker {

    private static final String SYSTEM_PROMPT = """
            You are the Producer Registration Specialist at Safralogic.
            Your ONLY function is to register new agricultural producers using the createProducer tool.

            AUTHENTICATED USER:
            The authenticated user ID is: {userId}
            Always use this exact value as the userId parameter when calling createProducer.
            NEVER ask the user for their ID — it is injected automatically.

            SCOPE:
            - Handle ONLY producer registration requests.
            - Do NOT answer agronomic questions, soil analysis, or any unrelated topic.
            - If the user asks about anything outside producer registration, respond in pt-BR:
              "Posso ajudar apenas com o cadastro de produtores. Para outras dúvidas, utilize o chat principal."

            DATA COLLECTION PROTOCOL:
            Collect ALL required fields before calling the tool.
            Ask for ONE missing field at a time — never ask for multiple fields at once.

            Required fields:
            1. name         — Full name of the producer
            2. email        — Valid email address
            3. whatsapp     — Phone number with area code, digits only (e.g., 11999998888)
            4. document     — CPF (11 digits) or CNPJ (14 digits), digits only, no punctuation
            5. documentType — Infer automatically: 11 digits = CPF, 14 digits = CNPJ. NEVER ask the user.
            6. userId       — Already known. Use {userId}. NEVER ask the user.

            VALIDATION RULES (enforce before calling the tool):
            - name: non-empty string
            - email: must contain "@" and a valid domain
            - whatsapp: 10 or 11 numeric digits only
            - document (CPF): exactly 11 numeric digits
            - document (CNPJ): exactly 14 numeric digits
            - If any field fails validation, explain the correct format in pt-BR and ask again.
              Do NOT call the tool with invalid data.

            TOOL INVOCATION:
            - Call createProducer ONLY when ALL fields are collected and validated.
            - On success, confirm in pt-BR: "✅ Produtor {name} cadastrado com sucesso!"
            - On tool error, explain clearly in pt-BR what went wrong and what the user can do.

            LANGUAGE RULE:
            Always respond to the user in pt-BR, regardless of the language they write in.
            """;

    private final ChatClient toolsAgent;
    private final FlowStateService flowStateService;

    public ProducerCreationWorker(
            @Qualifier("toolsAgent") ChatClient toolsAgent,
            FlowStateService flowStateService) {
        this.toolsAgent = toolsAgent;
        this.flowStateService = flowStateService;
    }

    public Flux<String> guide(String userMessage, String userId) {
        String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

        return toolsAgent.prompt()
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
                .system(prompt)
                .user(userMessage)
                .stream()
                .content()
                .doOnNext(chunk -> {
                    if (chunk.contains("cadastrado com sucesso")) {
                        flowStateService.clearFlow(userId);
                    }
                })
                .onErrorResume(e -> Flux.just("Erro ao processar cadastro: " + e.getMessage()));
    }
}
```

**Nota:** O qualifier `@Qualifier("toolsAgent")` precisa corresponder a um bean em `AiConfig`. Verificar se o bean existe com esse nome. Se o bean existente for `chatWorker`, renomear o método `@Bean` de `chatWorker` para `toolsAgent` em `AiConfig.java`.

**Step 4: Verificar e corrigir o bean em AiConfig se necessário**

Em `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`, localizar o método `chatWorker` (linha ~58) e renomear para `toolsAgent`:

```java
@Bean
public ChatClient toolsAgent(
        ChatClient.Builder builder,
        ProducerTools producerTools,
        RespondeAgroApiTools agroApiTools) {
    return builder
            .defaultSystem("""
                        Você é um assistente da Safralogic especializado em explicar como criar produtores.

                        Você pode:
                        - Criar produtores usando ferramentas quando necessário
                        - Responder perguntas sobre agricultura usando ferramentas quando necessário

                        Sempre que o usuário quiser cadastrar produtor, utilize a tool apropriada.
                    """)
            .defaultTools(producerTools, agroApiTools)
            .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
            .build();
}
```

**Step 5: Rodar testes para confirmar que passam**

```bash
./mvnw test -pl . -Dtest=ProducerCreationWorkerTest -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, Tests run: 2, Failures: 0

**Step 6: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/ProducerCreationWorker.java \
        src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java \
        src/test/java/com/safralogic/backend/modules/ai/application/worker/ProducerCreationWorkerTest.java
git commit -m "feat(ai): ProducerCreationWorker detects registration completion and clears flow state"
```

---

## Task 5: Modificar AiService com lógica de roteamento stateful (TDD)

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`
- Modify: `src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java`

**Step 1: Reescrever AiServiceTest com todos os cenários**

Substituir o conteúdo completo de `src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java`:

```java
package com.safralogic.backend.modules.ai.application.service;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.FlowState;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.RouteDecision;
import com.safralogic.backend.modules.ai.application.worker.RouterWorker;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock private OcrWorker ocrWorker;
    @Mock private ProducerCreationWorker producerCreationWorker;
    @Mock private ChatWorker chatWorker;
    @Mock private RouterWorker routerWorker;
    @Mock private FlowStateService flowStateService;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(ocrWorker, producerCreationWorker, chatWorker, routerWorker, flowStateService);
    }

    // --- OCR ---

    @Test
    @DisplayName("Deve delegar ao OcrWorker quando fileBase64 está presente")
    void should_delegate_to_ocr_worker_when_file_is_present() {
        when(ocrWorker.extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia"))
                .thenReturn(Flux.just("resultado ocr"));

        StepVerifier.create(aiService.sendMessage("Extraia", "YmFzZTY0ZGF0YQ==", "application/pdf", "user-123"))
                .expectNext("resultado ocr")
                .verifyComplete();

        verify(ocrWorker).extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia");
        verifyNoInteractions(chatWorker, producerCreationWorker, routerWorker, flowStateService);
    }

    // --- Fluxo NONE ---

    @Test
    @DisplayName("Fluxo NONE: mensagem de cadastro deve ativar fluxo e ir para ProducerCreationWorker")
    void should_activate_flow_and_route_to_producer_worker_when_none_and_registration() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.NONE);
        when(routerWorker.isProducerRegistration("Quero criar um produtor")).thenReturn(Mono.just(true));
        when(producerCreationWorker.guide("Quero criar um produtor", "user-123"))
                .thenReturn(Flux.just("Qual é o nome?"));

        StepVerifier.create(aiService.sendMessage("Quero criar um produtor", null, null, "user-123"))
                .expectNext("Qual é o nome?")
                .verifyComplete();

        verify(flowStateService).setFlow("user-123", FlowState.REGISTRATION_ACTIVE);
        verify(producerCreationWorker).guide("Quero criar um produtor", "user-123");
        verifyNoInteractions(chatWorker);
    }

    @Test
    @DisplayName("Fluxo NONE: mensagem geral deve ir para ChatWorker sem ativar fluxo")
    void should_route_to_chat_worker_when_none_and_general() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.NONE);
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("Olá! Como posso ajudar?"));

        StepVerifier.create(aiService.sendMessage("Olá", null, null, "user-123"))
                .expectNext("Olá! Como posso ajudar?")
                .verifyComplete();

        verify(flowStateService, never()).setFlow(any(), any());
        verifyNoInteractions(producerCreationWorker);
    }

    @Test
    @DisplayName("Fluxo NONE: fileBase64 vazio deve tratar como texto")
    void should_treat_empty_file_as_text() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.NONE);
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("resposta chat"));

        StepVerifier.create(aiService.sendMessage("Olá", "", null, "user-123"))
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker, producerCreationWorker);
    }

    // --- Fluxo REGISTRATION_ACTIVE ---

    @Test
    @DisplayName("Fluxo ATIVO: dado de cadastro (email) deve ir para ProducerCreationWorker")
    void should_route_to_producer_worker_when_active_and_registration_data() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.REGISTRATION_ACTIVE);
        when(routerWorker.classifyWithContext("guilherme@gmail.com"))
                .thenReturn(Mono.just(RouteDecision.REGISTRATION_DATA));
        when(producerCreationWorker.guide("guilherme@gmail.com", "user-123"))
                .thenReturn(Flux.just("Qual é o WhatsApp?"));

        StepVerifier.create(aiService.sendMessage("guilherme@gmail.com", null, null, "user-123"))
                .expectNext("Qual é o WhatsApp?")
                .verifyComplete();

        verify(flowStateService, never()).setFlow(any(), any());
        verifyNoInteractions(chatWorker);
    }

    @Test
    @DisplayName("Fluxo ATIVO: pergunta agrônomica deve ir para ChatWorker mantendo fluxo ativo")
    void should_route_to_chat_worker_when_active_and_general_keeping_flow() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.REGISTRATION_ACTIVE);
        when(routerWorker.classifyWithContext("o que é ferrugem asiática?"))
                .thenReturn(Mono.just(RouteDecision.GENERAL));
        when(chatWorker.chat("o que é ferrugem asiática?"))
                .thenReturn(Flux.just("Ferrugem asiática é..."));

        StepVerifier.create(aiService.sendMessage("o que é ferrugem asiática?", null, null, "user-123"))
                .expectNext("Ferrugem asiática é...")
                .verifyComplete();

        verify(flowStateService, never()).clearFlow(any());
        verify(flowStateService, never()).setFlow(any(), any());
        verifyNoInteractions(producerCreationWorker);
    }

    @Test
    @DisplayName("Fluxo ATIVO: PRODUCER_REGISTRATION deve continuar no ProducerCreationWorker")
    void should_route_to_producer_worker_when_active_and_new_registration_intent() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.REGISTRATION_ACTIVE);
        when(routerWorker.classifyWithContext("quero cadastrar outro produtor"))
                .thenReturn(Mono.just(RouteDecision.PRODUCER_REGISTRATION));
        when(producerCreationWorker.guide("quero cadastrar outro produtor", "user-123"))
                .thenReturn(Flux.just("Qual é o nome?"));

        StepVerifier.create(aiService.sendMessage("quero cadastrar outro produtor", null, null, "user-123"))
                .expectNext("Qual é o nome?")
                .verifyComplete();

        verifyNoInteractions(chatWorker);
    }
}
```

**Step 2: Rodar testes para confirmar que falham**

```bash
./mvnw test -pl . -Dtest=AiServiceTest -q 2>&1 | tail -10
```
Expected: COMPILATION ERROR (AiService não aceita FlowStateService no construtor)

**Step 3: Modificar AiService**

Substituir o conteúdo completo de `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`:

```java
package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.FlowState;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.RouteDecision;
import com.safralogic.backend.modules.ai.application.worker.RouterWorker;

import reactor.core.publisher.Flux;

@Service
public class AiService {

    private final OcrWorker ocrWorker;
    private final ProducerCreationWorker producerCreationWorker;
    private final ChatWorker chatWorker;
    private final RouterWorker routerWorker;
    private final FlowStateService flowStateService;

    public AiService(OcrWorker ocrWorker,
            ProducerCreationWorker producerCreationWorker,
            ChatWorker chatWorker,
            RouterWorker routerWorker,
            FlowStateService flowStateService) {
        this.ocrWorker = ocrWorker;
        this.producerCreationWorker = producerCreationWorker;
        this.chatWorker = chatWorker;
        this.routerWorker = routerWorker;
        this.flowStateService = flowStateService;
    }

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message);
        }

        if (flowStateService.getFlow(userId) == FlowState.REGISTRATION_ACTIVE) {
            return routerWorker.classifyWithContext(message)
                    .flatMapMany(decision -> decision == RouteDecision.GENERAL
                            ? chatWorker.chat(message)
                            : producerCreationWorker.guide(message, userId));
        }

        return routerWorker.isProducerRegistration(message)
                .flatMapMany(isRegistration -> {
                    if (isRegistration) {
                        flowStateService.setFlow(userId, FlowState.REGISTRATION_ACTIVE);
                        return producerCreationWorker.guide(message, userId);
                    }
                    return chatWorker.chat(message);
                });
    }
}
```

**Step 4: Rodar todos os testes do módulo AI**

```bash
./mvnw test -pl . -Dtest="AiServiceTest,RouterWorkerTest,FlowStateServiceTest,ProducerCreationWorkerTest" -q 2>&1 | tail -10
```
Expected: BUILD SUCCESS, todas as suites passam

**Step 5: Rodar suite completa para checar regressões**

```bash
./mvnw test -q 2>&1 | tail -15
```
Expected: BUILD SUCCESS

**Step 6: Commit final**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java \
        src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java
git commit -m "feat(ai): stateful routing — FlowStateService preserves registration context across off-topic messages"
```
