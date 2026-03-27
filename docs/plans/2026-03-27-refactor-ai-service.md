# AiService Refactoring — Thin Service (Abordagem A)

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Transformar AiService em um roteador fino e limpo, corrigindo 4 bugs reais e eliminando lógica duplicada/errada.

**Architecture:** AiService roteia exclusivamente (arquivo → OcrWorker, sem arquivo → chatAgent direto). OcrWorker é dono do seu system prompt e usa a API semântica correta do Spring AI. AiConfig é dono dos system prompts dos agentes.

**Tech Stack:** Spring AI 1.1.3, Spring WebFlux (Flux), Mockito + JUnit 5

---

## Bugs corrigidos por este plano

| # | Bug | Local |
|---|-----|-------|
| 1 | `@Qualifier` com `@RequiredArgsConstructor` não funciona | `AiService.java` |
| 2 | System prompt duplicado (AiConfig define um, AiService sobrescreve outro) | `AiService.java` |
| 3 | Wrapper JSON manual (`tool_start`, `token`, `escapeJson`) — deve ser stream puro | `AiService.java` |
| 4 | OcrWorker coloca system prompt dentro de `.user()` — deve ser `.system()` | `OcrWorker.java` |

---

### Task 1: Refatorar OcrWorker — separar `.system()` do `.user()`

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/OcrWorker.java`

**Contexto:**
A API correta do Spring AI é `.system(prompt)` para instruções fixas do agente e `.user(u -> u.text(...).media(...))` para a mensagem do usuário com o arquivo. Hoje o OcrWorker mistura tudo no `.user()`.

**Step 1: Ajustar OcrWorker para usar `.system()` + `.user()` separados**

Substituir o corpo de `extractTextStream` pelo seguinte:

```java
public Flux<String> extractTextStream(String fileBase64, String mimeType, String userMessage) {
    if (fileBase64 == null || fileBase64.isEmpty()) {
        return Flux.empty();
    }

    byte[] fileBytes = Base64.getDecoder().decode(fileBase64);

    String systemPrompt = """
            Você é o Especialista em Vision e Documentos da Safralogic.
            Sua missão é realizar a extração de alta fidelidade de laudos técnicos.

            TAREFA: Extrair TODOS os dados e entregar exatamente estas 4 tabelas Markdown:

            ### 1. Fertilidade (cmolc/dm³ e mg/dm³)
            Colunas: | Lab. | Amostra | Ca | Mg | Al | H+Al | K | K (mg) | P (Mel) |

            ### 2. Micronutrientes (mg/dm³)
            Colunas: | Lab. | Amostra | S | Na | Zn | B | Cu | Fe | Mn |

            ### 3. Dados Complementares
            Colunas: | Lab. | Amostra | CTC | V% | m% | Ca/Mg | Mat.Org. | Carbono |

            ### 4. pH e Textura (g/Kg)
            Colunas: | Lab. | Amostra | pH CaCl₂ | Argila | Limo | Areia |

            REGRAS DE OURO:
            1. Use "—" para valores não encontrados. NÃO oculte colunas ou linhas.
            2. Verifique a coerência técnica: V% = (Ca+Mg+K)/CTC * 100.
            """;

    return ocrAgent.prompt()
            .system(systemPrompt)
            .user(u -> u
                    .text(userMessage)
                    .media(new Media(MimeType.valueOf(mimeType), new ByteArrayResource(fileBytes))))
            .stream()
            .content();
}
```

**Step 2: Compilar**

```bash
./mvnw compile -q
```
Esperado: sem erros.

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/OcrWorker.java
git commit -m "refactor(ai): separate system prompt from user message in OcrWorker"
```

---

### Task 2: Refatorar AiService — construtor explícito + routing limpo

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`

**Contexto:**
- `@Qualifier` não funciona com `@RequiredArgsConstructor` — Lombok gera construtor sem informação de qualifier.
- O service sobrescreve o system prompt do AiConfig com outro diferente via `.system()` — duplicidade.
- O wrapper JSON (`tool_start`, `token`, `escapeJson`) deve ser removido — stream puro.
- `SoilAnalysisWorker` estava comentado e pode ser removido do import/injeção.

**Step 1: Reescrever AiService**

```java
package com.safralogic.backend.modules.ai.application.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.OcrWorker;

import reactor.core.publisher.Flux;

@Service
public class AiService {

    private final OcrWorker ocrWorker;
    private final ChatClient chatAgent;

    public AiService(OcrWorker ocrWorker, @Qualifier("chatAgent") ChatClient chatAgent) {
        this.ocrWorker = ocrWorker;
        this.chatAgent = chatAgent;
    }

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message);
        }

        return chatAgent.prompt()
                .user(message)
                .stream()
                .content();
    }
}
```

**Step 2: Compilar**

```bash
./mvnw compile -q
```
Esperado: sem erros.

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java
git commit -m "refactor(ai): thin AiService with explicit constructor and pure stream routing"
```

---

### Task 3: Escrever testes unitários para AiService

**Files:**
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java`

**Contexto:**
Testar apenas a lógica de roteamento: com arquivo → delega ao OcrWorker; sem arquivo → delega ao chatAgent. O ChatClient fluent API precisa de mock encadeado.

**Step 1: Escrever os testes**

```java
package com.safralogic.backend.modules.ai.application.service;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.worker.OcrWorker;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock
    private OcrWorker ocrWorker;

    @Mock
    private ChatClient chatAgent;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.StreamResponseSpec streamSpec;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(ocrWorker, chatAgent);
    }

    @Test
    @DisplayName("Deve delegar ao OcrWorker quando fileBase64 está presente")
    void should_delegate_to_ocr_worker_when_file_is_present() {
        String fileBase64 = "base64data";
        String mimeType = "application/pdf";
        String message = "Extraia os dados";

        when(ocrWorker.extractTextStream(fileBase64, mimeType, message))
                .thenReturn(Flux.just("resultado ocr"));

        Flux<String> result = aiService.sendMessage(message, fileBase64, mimeType);

        StepVerifier.create(result)
                .expectNext("resultado ocr")
                .verifyComplete();

        verify(ocrWorker).extractTextStream(fileBase64, mimeType, message);
        verifyNoInteractions(chatAgent);
    }

    @Test
    @DisplayName("Deve delegar ao chatAgent quando fileBase64 é null")
    void should_delegate_to_chat_agent_when_file_is_null() {
        String message = "Olá";

        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(message)).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("resposta chat"));

        Flux<String> result = aiService.sendMessage(message, null, null);

        StepVerifier.create(result)
                .expectNext("resposta chat")
                .verifyComplete();

        verify(chatAgent).prompt();
        verifyNoInteractions(ocrWorker);
    }

    @Test
    @DisplayName("Deve delegar ao chatAgent quando fileBase64 é vazio")
    void should_delegate_to_chat_agent_when_file_is_empty() {
        String message = "Olá";

        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(message)).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("resposta chat"));

        Flux<String> result = aiService.sendMessage(message, "", null);

        StepVerifier.create(result)
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker);
    }
}
```

**Step 2: Verificar dependência reactor-test no pom.xml**

```bash
grep -n "reactor-test" pom.xml
```
Se não existir, adicionar em `<dependencies>`:
```xml
<dependency>
    <groupId>io.projectreactor</groupId>
    <artifactId>reactor-test</artifactId>
    <scope>test</scope>
</dependency>
```

**Step 3: Rodar os testes**

```bash
./mvnw test -pl . -Dtest=AiServiceTest -q
```
Esperado: 3 testes passando.

**Step 4: Commit**

```bash
git add src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceTest.java pom.xml
git commit -m "test(ai): add unit tests for AiService routing logic"
```

---

### Task 4: Verificação final — compilação e todos os testes

**Step 1: Compilar tudo**

```bash
./mvnw compile -q
```
Esperado: sem erros.

**Step 2: Rodar todos os testes**

```bash
./mvnw test -q
```
Esperado: todos os testes passando, sem regressões.

**Step 3: Commit final se necessário**

Se nenhuma mudança pendente, apenas verificar:
```bash
git status
```
