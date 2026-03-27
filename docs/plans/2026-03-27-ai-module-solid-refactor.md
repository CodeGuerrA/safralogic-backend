# AI Module SOLID/Clean Code Refactor — Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Alinhar o módulo AI com arquitetura hexagonal, SOLID e Clean Code — corrigindo pacotes sem semântica, violações de camada, inconsistências arquiteturais e código morto.

**Architecture:** Todos os agentes AI passam a ser encapsulados em Workers (SRP). `AiService` vira orquestrador puro sem dependências diretas de `ChatClient`. `AgroApiResult` sai do domínio e vai para a infrastructure onde é produzido e consumido. Pacote `adapter/agro` renomeado para `adapter/embrapa`.

**Tech Stack:** Java 21, Spring Boot 3, Spring AI 1.1.3, JUnit 5 + Mockito, Reactor.

---

### Task 1: Renomear pacote `adapter/agro` → `adapter/embrapa`

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiClient.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiSearchResponse.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiTokenResponse.java`
- Modify: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiClientTest.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiTools.java`

**Step 1: Criar diretório de destino e mover arquivos**

```bash
mkdir -p src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa
mkdir -p src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa

mv src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiClient.java \
   src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa/

mv src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiSearchResponse.java \
   src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa/

mv src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiTokenResponse.java \
   src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa/

mv src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro/AgroApiClientTest.java \
   src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa/

rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro
rmdir src/test/java/com/safralogic/backend/modules/ai/infrastructure/adapter/agro
```

**Step 2: Atualizar declaração de pacote em `AgroApiClient.java`**

Alterar linha 1:
```java
// antes:
package com.safralogic.backend.modules.ai.infrastructure.adapter.agro;
// depois:
package com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa;
```

**Step 3: Atualizar declaração de pacote em `AgroApiSearchResponse.java`**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa;
```

**Step 4: Atualizar declaração de pacote em `AgroApiTokenResponse.java`**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa;
```

**Step 5: Atualizar `AgroApiClientTest.java` — pacote e import**

```java
package com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa;

// import permanece interno ao mesmo pacote — sem mudança de import necessária
```

**Step 6: Atualizar `AgroApiTools.java` — import do cliente**

```java
// antes:
import com.safralogic.backend.modules.ai.infrastructure.adapter.agro.AgroApiClient;
// depois:
import com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa.AgroApiClient;
```

**Step 7: Atualizar `AgroApiToolsTest.java` — import**

Em `src/test/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiToolsTest.java`:
```java
// antes:
import com.safralogic.backend.modules.ai.infrastructure.adapter.agro.AgroApiClient;
// depois:
import com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa.AgroApiClient;
```

**Step 8: Compilar**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 9: Rodar testes do pacote embrapa + tools**
```bash
./mvnw test -Dtest="AgroApiClientTest,AgroApiToolsTest" -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, 4 tests passed

---

### Task 2: Mover `AgroApiResult` de `domain/dto` → `infrastructure/adapter/embrapa`

**Contexto:** `AgroApiResult` é produzido por `AgroApiClient` e consumido por `AgroApiTools` — ambos em infrastructure. Ele não representa um conceito do domínio; é um DTO de resultado de API externa. Pertence à infrastructure.

**Files:**
- Move: `src/main/java/com/safralogic/backend/modules/ai/domain/dto/AgroApiResult.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa/AgroApiClient.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiTools.java`
- Modify: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/tools/AgroApiToolsTest.java`

**Step 1: Mover o arquivo**
```bash
mv src/main/java/com/safralogic/backend/modules/ai/domain/dto/AgroApiResult.java \
   src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/embrapa/
rmdir src/main/java/com/safralogic/backend/modules/ai/domain/dto
```

**Step 2: Atualizar declaração de pacote em `AgroApiResult.java`**

```java
// antes:
package com.safralogic.backend.modules.ai.domain.dto;
// depois:
package com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa;
```

**Step 3: Atualizar import em `AgroApiClient.java`**

Remover o import antigo, nenhum novo import necessário (mesmo pacote):
```java
// remover:
import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
```

**Step 4: Atualizar import em `AgroApiTools.java`**

```java
// antes:
import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
// depois:
import com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa.AgroApiResult;
```

**Step 5: Atualizar import em `AgroApiToolsTest.java`**

```java
// antes:
import com.safralogic.backend.modules.ai.domain.dto.AgroApiResult;
// depois:
import com.safralogic.backend.modules.ai.infrastructure.adapter.embrapa.AgroApiResult;
```

**Step 6: Compilar**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 7: Rodar testes afetados**
```bash
./mvnw test -Dtest="AgroApiClientTest,AgroApiToolsTest" -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, 4 tests passed

---

### Task 3: Criar `RouterWorker` com teste

**Contexto:** Extrai a lógica de classificação de mensagens do `AiService`. `RouterWorker` encapsula o `routerAgent` exatamente como `OcrWorker` encapsula o `ocrAgent`. `AiService` para de depender de `ChatClient` diretamente.

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/worker/RouterWorker.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/worker/RouterWorkerTest.java`

**Step 1: Escrever o teste primeiro (RED)**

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
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private RouterWorker routerWorker;

    @BeforeEach
    void setUp() {
        routerWorker = new RouterWorker(routerAgent);
    }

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
}
```

**Step 2: Rodar e confirmar que falha (classe não existe)**
```bash
./mvnw test -Dtest=RouterWorkerTest -q 2>&1 | tail -5
```
Expected: FAIL — compilation error

**Step 3: Implementar `RouterWorker`**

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

    public RouterWorker(@Qualifier("routerAgent") ChatClient routerAgent) {
        this.routerAgent = routerAgent;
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
}
```

**Step 4: Rodar testes**
```bash
./mvnw test -Dtest=RouterWorkerTest -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, 3 tests passed

---

### Task 4: Criar `ChatWorker` com teste

**Contexto:** Encapsula o `chatAgent` exatamente como os demais workers encapsulam seus agentes. Elimina o uso inline de `ChatClient` no `AiService`.

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/worker/ChatWorker.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/worker/ChatWorkerTest.java`

**Step 1: Escrever o teste primeiro (RED)**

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
class ChatWorkerTest {

    @Mock private ChatClient chatAgent;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private ChatWorker chatWorker;

    @BeforeEach
    void setUp() {
        chatWorker = new ChatWorker(chatAgent);
    }

    @Test
    @DisplayName("Deve retornar stream de resposta do chatAgent")
    void should_stream_response_from_chat_agent() {
        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("Olá! ", "Como posso ajudar?"));

        StepVerifier.create(chatWorker.chat("Olá"))
                .expectNext("Olá! ")
                .expectNext("Como posso ajudar?")
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar mensagem de erro quando chatAgent falha")
    void should_return_error_message_on_failure() {
        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.error(new RuntimeException("API down")));

        StepVerifier.create(chatWorker.chat("Olá"))
                .expectNextMatches(msg -> msg.contains("Erro ao processar mensagem"))
                .verifyComplete();
    }
}
```

**Step 2: Rodar e confirmar que falha**
```bash
./mvnw test -Dtest=ChatWorkerTest -q 2>&1 | tail -5
```
Expected: FAIL — compilation error

**Step 3: Implementar `ChatWorker`**

```java
package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;

@Component
public class ChatWorker {

    private final ChatClient chatAgent;

    public ChatWorker(@Qualifier("chatAgent") ChatClient chatAgent) {
        this.chatAgent = chatAgent;
    }

    public Flux<String> chat(String message) {
        return chatAgent.prompt()
                .user(message)
                .stream()
                .content()
                .onErrorResume(e -> Flux.just("Erro ao processar mensagem: " + e.getMessage()));
    }
}
```

**Step 4: Rodar testes**
```bash
./mvnw test -Dtest=ChatWorkerTest -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, 2 tests passed

---

### Task 5: Refatorar `AiService` e `AiServiceTest`

**Contexto:** `AiService` passa a depender apenas de Workers — zero `ChatClient` direto, zero `@Qualifier` no construtor. `AiServiceTest` simplifica drasticamente: apenas mocks de Workers, sem cadeia de mocks do Spring AI.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`
- Modify: `src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java`

**Step 1: Substituir `AiService.java` completo**

```java
package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.RouterWorker;

import reactor.core.publisher.Flux;

@Service
public class AiService {

    private final OcrWorker ocrWorker;
    private final ProducerCreationWorker producerCreationWorker;
    private final ChatWorker chatWorker;
    private final RouterWorker routerWorker;

    public AiService(OcrWorker ocrWorker,
            ProducerCreationWorker producerCreationWorker,
            ChatWorker chatWorker,
            RouterWorker routerWorker) {
        this.ocrWorker = ocrWorker;
        this.producerCreationWorker = producerCreationWorker;
        this.chatWorker = chatWorker;
        this.routerWorker = routerWorker;
    }

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message);
        }

        return routerWorker.isProducerRegistration(message)
                .flatMapMany(isProducerRegistration -> isProducerRegistration
                        ? producerCreationWorker.guide(message, userId)
                        : chatWorker.chat(message));
    }
}
```

**Step 2: Substituir `AiServiceTest.java` completo**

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
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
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

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(ocrWorker, producerCreationWorker, chatWorker, routerWorker);
    }

    @Test
    @DisplayName("Deve delegar ao OcrWorker quando fileBase64 está presente")
    void should_delegate_to_ocr_worker_when_file_is_present() {
        when(ocrWorker.extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia"))
                .thenReturn(Flux.just("resultado ocr"));

        StepVerifier.create(aiService.sendMessage("Extraia", "YmFzZTY0ZGF0YQ==", "application/pdf", "user-123"))
                .expectNext("resultado ocr")
                .verifyComplete();

        verify(ocrWorker).extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia");
        verifyNoInteractions(chatWorker, producerCreationWorker, routerWorker);
    }

    @Test
    @DisplayName("Deve delegar ao ProducerCreationWorker quando mensagem é sobre produtor")
    void should_delegate_to_producer_worker_when_producer_related() {
        when(routerWorker.isProducerRegistration("Quero criar um produtor")).thenReturn(Mono.just(true));
        when(producerCreationWorker.guide("Quero criar um produtor", "user-123"))
                .thenReturn(Flux.just("Vou ajudar com o cadastro"));

        StepVerifier.create(aiService.sendMessage("Quero criar um produtor", null, null, "user-123"))
                .expectNext("Vou ajudar com o cadastro")
                .verifyComplete();

        verify(producerCreationWorker).guide("Quero criar um produtor", "user-123");
        verifyNoInteractions(chatWorker, ocrWorker);
    }

    @Test
    @DisplayName("Deve delegar ao ChatWorker quando fileBase64 é null e não relacionado a produtor")
    void should_delegate_to_chat_worker_when_file_is_null() {
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("resposta chat"));

        StepVerifier.create(aiService.sendMessage("Olá", null, null, "user-123"))
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker, producerCreationWorker);
    }

    @Test
    @DisplayName("Deve delegar ao ChatWorker quando fileBase64 é vazio")
    void should_delegate_to_chat_worker_when_file_is_empty() {
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("resposta chat"));

        StepVerifier.create(aiService.sendMessage("Olá", "", null, "user-123"))
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker, producerCreationWorker);
    }
}
```

**Step 3: Rodar testes do serviço**
```bash
./mvnw test -Dtest=AiServiceTest -q 2>&1 | tail -5
```
Expected: BUILD SUCCESS, 4 tests passed

---

### Task 6: Limpeza — código morto e diretórios vazios

**Files:**
- Delete: `src/main/java/com/safralogic/backend/modules/ai/api/dto/response/ChatResponse.java`
- Delete: vários diretórios vazios

**Step 1: Verificar que `ChatResponse.java` não é importado em lugar nenhum**
```bash
grep -r "ChatResponse" src/
```
Expected: nenhum resultado (arquivo é código morto)

**Step 2: Deletar `ChatResponse.java`**
```bash
rm src/main/java/com/safralogic/backend/modules/ai/api/dto/response/ChatResponse.java
rmdir src/main/java/com/safralogic/backend/modules/ai/api/dto/response
```

**Step 3: Deletar diretórios vazios**
```bash
rmdir src/main/java/com/safralogic/backend/modules/ai/api/mapper
rmdir src/main/java/com/safralogic/backend/modules/ai/application/facade
rmdir src/main/java/com/safralogic/backend/modules/ai/domain/entity
rmdir src/main/java/com/safralogic/backend/modules/ai/domain/enums
rmdir src/main/java/com/safralogic/backend/modules/ai/domain/port
rmdir src/main/java/com/safralogic/backend/modules/ai/domain
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/openai
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/external/worker
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/external
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/repository/adapter
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/repository/entity
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/repository/mapper
rmdir src/main/java/com/safralogic/backend/modules/ai/infrastructure/repository
```

NOTA: o `rmdir` para `domain/` só funcionará se os subdiretórios foram removidos primeiro. Se o `domain/` ainda contiver a pasta `dto/` (que foi esvaziada no Task 2), o `rmdir` acusará erro — nesse caso, `dto/` já foi removido no Task 2, então pode prosseguir.

**Step 4: Compilar**
```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

---

### Task 7: Verificação final

**Step 1: Rodar todos os testes**
```bash
./mvnw test -q 2>&1 | grep -E "(Tests run|BUILD)" | tail -5
```
Expected: BUILD SUCCESS, todos os testes passam

**Step 2: Build completo**
```bash
./mvnw package -DskipTests -q
```
Expected: BUILD SUCCESS

**Step 3: Verificar estrutura final do módulo AI**
```bash
find src -path "*/modules/ai/*" -type f -name "*.java" | sort
```

Expected — estrutura limpa:
```
modules/ai/
  api/
    controller/AiController.java
    dto/request/ChatRequest.java
  application/
    exception/AiIntegrationException.java
    service/AiService.java
    worker/
      ChatWorker.java
      OcrWorker.java
      ProducerCreationWorker.java
      RouterWorker.java
      SoilAnalysisWorker.java
  infrastructure/
    adapter/embrapa/
      AgroApiClient.java
      AgroApiResult.java
      AgroApiSearchResponse.java
      AgroApiTokenResponse.java
    config/
      AgroApiProperties.java
      AiConfig.java
    tools/
      AgroApiTools.java
      ProducerTools.java
```
