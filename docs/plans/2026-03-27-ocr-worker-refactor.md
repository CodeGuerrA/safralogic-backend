# OcrWorker Refactoring — Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Refatorar OcrWorker para pipeline de 2 etapas com schema 100% adaptativo para qualquer laboratório do Brasil.

**Architecture:** OcrWorker orquestra internamente: Step 1 — Vision extrai rawJson fiel ao lab; Step 2 — SoilAnalysisWorker normaliza rawJson em tabelas Markdown adaptativas + metadados básicos. AiService e AiController sem nenhuma mudança.

**Tech Stack:** Spring AI 1.1.3, Spring WebFlux (Flux/Mono), Mockito + JUnit 5 + reactor-test

---

### Task 1: Criar AiIntegrationException

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/exception/AiIntegrationException.java`

**Step 1: Criar a exceção**

```java
package com.safralogic.backend.modules.ai.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

public class AiIntegrationException extends BusinessException {

    public AiIntegrationException(String message) {
        super("AI_INTEGRATION_ERROR", message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    public AiIntegrationException(String message, Throwable cause) {
        super("AI_INTEGRATION_ERROR", message, cause, HttpStatus.BAD_GATEWAY);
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
git add src/main/java/com/safralogic/backend/modules/ai/application/exception/AiIntegrationException.java
git commit -m "feat(ai): add AiIntegrationException for AI module error handling"
```

---

### Task 2: Ajustar AiConfig

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java`

**Contexto:**
- O bean `ocrAgent` tem um `defaultSystem(...)` que é sempre sobrescrito por `OcrWorker.system()` — dead code. Remover.
- Adicionar bean `normalizationAgent` para o Step 2 (text-only, sem visão).
- `ChatClient.Builder` é prototype-scoped no Spring AI — cada injeção cria uma instância independente. Os dois beans podem receber o mesmo `builder` como parâmetro sem conflito.

**Step 1: Reescrever AiConfig**

```java
package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.infrastructure.tools.ProducerTools;

@Configuration
public class AiConfig {

    @Bean
    public ChatClient chatAgent(ChatClient.Builder builder, ProducerTools producerTools) {
        return builder
                .defaultSystem("Você é um assistente da Safralogic que explica dados agrícolas.")
                .defaultTools(producerTools)
                .build();
    }

    @Bean
    public ChatClient ocrAgent(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    public ChatClient normalizationAgent(ChatClient.Builder builder) {
        return builder.build();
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
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
git commit -m "refactor(ai): remove dead defaultSystem from ocrAgent, add normalizationAgent bean"
```

---

### Task 3: Reescrever SoilAnalysisWorker com TDD

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/SoilAnalysisWorker.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/worker/SoilAnalysisWorkerTest.java`

**Contexto:**
- A assinatura atual é `interpret(String extractedText, String userMessage)` com `chatAgent`.
- Nova assinatura: `normalizeStream(String rawJson)` com `normalizationAgent`.
- Remove sample IDs hardcoded (063930...) — eram dados de teste em código de produção.
- O prompt instrui o LLM a criar tabelas 100% adaptativas com base no que o JSON contém.

**Step 1: Escrever os testes**

```java
package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class SoilAnalysisWorkerTest {

    @Mock
    private ChatClient normalizationAgent;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.StreamResponseSpec streamSpec;

    private SoilAnalysisWorker soilAnalysisWorker;

    @BeforeEach
    void setUp() {
        soilAnalysisWorker = new SoilAnalysisWorker(normalizationAgent);
    }

    @Test
    @DisplayName("Deve retornar stream de tabelas quando rawJson é válido")
    void should_return_stream_when_raw_json_is_valid() {
        String rawJson = "{\"lab\":\"Lab X\",\"data_laudo\":\"2026-03-27\",\"num_amostras\":2,\"amostras\":[]}";

        when(normalizationAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("## Lab X | 2026-03-27 | 2 amostras"));

        StepVerifier.create(soilAnalysisWorker.normalizeStream(rawJson))
                .expectNext("## Lab X | 2026-03-27 | 2 amostras")
                .verifyComplete();

        verify(normalizationAgent).prompt();
    }

    @Test
    @DisplayName("Deve retornar erro quando rawJson é vazio")
    void should_return_error_when_raw_json_is_empty() {
        StepVerifier.create(soilAnalysisWorker.normalizeStream(""))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(normalizationAgent);
    }

    @Test
    @DisplayName("Deve retornar erro quando rawJson é null")
    void should_return_error_when_raw_json_is_null() {
        StepVerifier.create(soilAnalysisWorker.normalizeStream(null))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(normalizationAgent);
    }
}
```

**Step 2: Rodar os testes (devem falhar)**

```bash
./mvnw test -pl . -Dtest=SoilAnalysisWorkerTest -q 2>&1 | tail -5
```
Esperado: FAIL — `normalizeStream` não existe com essa assinatura.

**Step 3: Reescrever SoilAnalysisWorker**

```java
package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;

@Component
public class SoilAnalysisWorker {

    private static final String NORMALIZATION_PROMPT = """
            You are a soil analysis data formatter for Brazilian agricultural labs.
            You receive a JSON with raw soil analysis data extracted from a lab report.
            Your task is to organize and present this data clearly in Markdown.

            RULES:
            1. Start with a metadata line: ## {lab} | {data_laudo} | {num_amostras} amostras
               Use the exact values from the JSON fields "lab", "data_laudo", and "num_amostras".
               If a field is null, write "—" in its place.
            2. Analyze all "campos" keys across all samples and group related fields into
               logical Markdown tables. Examples of logical groups:
               - pH (pH CaCl2, pH H2O, pH SMP)
               - Macronutrientes (P, K, Ca, Mg, Al, H+Al, CTC, SB, V%, m%)
               - Micronutrientes (B, Cu, Fe, Mn, Zn, S, Na)
               - Textura (Argila, Limo, Areia)
               - Dados Complementares (Mat. Org., Carbono, etc.)
            3. Create ONLY tables for groups that have at least one field with data.
               Do NOT create empty tables.
            4. Include ONLY columns that have at least one non-null value across all samples.
            5. Use "—" for missing values within a table.
            6. Preserve original lab column names in table headers — do NOT rename them.
            7. Each table must have a "Amostra" column as the first column (sample ID).
            8. Output clean Markdown only — no preamble, no explanation, no code blocks.
            9. Always respond in pt-BR.
            """;

    private final ChatClient normalizationAgent;

    public SoilAnalysisWorker(@Qualifier("normalizationAgent") ChatClient normalizationAgent) {
        this.normalizationAgent = normalizationAgent;
    }

    public Flux<String> normalizeStream(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return Flux.error(new AiIntegrationException("Dados brutos não encontrados para normalização"));
        }

        return normalizationAgent.prompt()
                .system(NORMALIZATION_PROMPT)
                .user(rawJson)
                .stream()
                .content()
                .onErrorMap(e -> !(e instanceof AiIntegrationException),
                        e -> new AiIntegrationException("Falha na normalização: " + e.getMessage(), e));
    }
}
```

**Step 4: Rodar os testes**

```bash
./mvnw test -pl . -Dtest=SoilAnalysisWorkerTest -q 2>&1 | tail -8
```
Esperado: `Tests run: 3, Failures: 0, Errors: 0`.

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/SoilAnalysisWorker.java \
        src/test/java/com/safralogic/backend/modules/ai/application/worker/SoilAnalysisWorkerTest.java
git commit -m "refactor(ai): rewrite SoilAnalysisWorker with adaptive normalization prompt and new API"
```

---

### Task 4: Reescrever OcrWorker com TDD

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/OcrWorker.java`
- Create: `src/test/java/com/safralogic/backend/modules/ai/application/worker/OcrWorkerTest.java`

**Contexto:**
- OcrWorker recebe `SoilAnalysisWorker` via constructor injection (novo).
- Step 1: `extractRaw()` — envia arquivo ao Vision, coleta stream em `Mono<String>` com `.collect(Collectors.joining())`.
- Step 2: `soilAnalysisWorker.normalizeStream(rawJson)` — delega normalização.
- Pipeline: `extractRaw(...).filter(...).switchIfEmpty(...).flatMapMany(soilAnalysisWorker::normalizeStream)`.
- `userMessage` é ignorado no Step 1 — OCR sempre faz extração máxima, independente do que o usuário perguntou.
- MIME allowlist validada antes de decodificar base64.

**Step 1: Escrever os testes**

```java
package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Base64;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class OcrWorkerTest {

    @Mock
    private ChatClient ocrAgent;

    @Mock
    private SoilAnalysisWorker soilAnalysisWorker;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.StreamResponseSpec streamSpec;

    private OcrWorker ocrWorker;

    private static final String VALID_BASE64 = Base64.getEncoder()
            .encodeToString("fake-pdf-content".getBytes());
    private static final String VALID_MIME = "application/pdf";
    private static final String RAW_JSON = "{\"lab\":\"Lab\",\"data_laudo\":null,\"num_amostras\":1,\"amostras\":[]}";

    @BeforeEach
    void setUp() {
        ocrWorker = new OcrWorker(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve executar pipeline Step1→Step2 quando input é válido")
    @SuppressWarnings("unchecked")
    void should_execute_full_pipeline_when_input_is_valid() {
        when(ocrAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just(RAW_JSON));

        when(soilAnalysisWorker.normalizeStream(RAW_JSON)).thenReturn(Flux.just("## Lab | — | 1 amostras"));

        StepVerifier.create(ocrWorker.extractTextStream(VALID_BASE64, VALID_MIME, "qualquer mensagem"))
                .expectNext("## Lab | — | 1 amostras")
                .verifyComplete();

        verify(ocrAgent).prompt();
        verify(soilAnalysisWorker).normalizeStream(RAW_JSON);
    }

    @Test
    @DisplayName("Deve retornar erro quando fileBase64 é null")
    void should_return_error_when_file_is_null() {
        StepVerifier.create(ocrWorker.extractTextStream(null, VALID_MIME, "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve retornar erro quando fileBase64 é vazio")
    void should_return_error_when_file_is_empty() {
        StepVerifier.create(ocrWorker.extractTextStream("", VALID_MIME, "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve retornar erro quando MIME não é suportado")
    void should_return_error_when_mime_is_not_supported() {
        StepVerifier.create(ocrWorker.extractTextStream(VALID_BASE64, "text/plain", "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve retornar erro quando base64 é inválido")
    void should_return_error_when_base64_is_invalid() {
        StepVerifier.create(ocrWorker.extractTextStream("!!!not-base64!!!", VALID_MIME, "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }
}
```

**Step 2: Rodar os testes (devem falhar)**

```bash
./mvnw test -pl . -Dtest=OcrWorkerTest -q 2>&1 | tail -5
```
Esperado: FAIL — `OcrWorker` não tem `SoilAnalysisWorker` no construtor.

**Step 3: Reescrever OcrWorker**

```java
package com.safralogic.backend.modules.ai.application.worker;

import java.util.Base64;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class OcrWorker {

    private static final String EXTRACTION_PROMPT = """
            You are a precision document extraction system.
            Your ONLY task is to extract all data from this soil analysis lab report and return it as JSON.

            RULES:
            1. Preserve ALL column names EXACTLY as they appear in the document.
               Do NOT translate, rename, or normalize column names.
            2. Extract ALL samples and rows found in the document.
            3. Extract lab metadata: lab name, report date, total number of samples.
            4. If a value is missing, illegible, or not present, use null.
            5. Output ONLY valid JSON — no explanation, no markdown, no preamble, no code block.

            REQUIRED OUTPUT FORMAT:
            {
              "lab": "exact lab name from document or null",
              "data_laudo": "YYYY-MM-DD or null",
              "num_amostras": <integer>,
              "amostras": [
                {
                  "id": "sample identifier as shown in document",
                  "campos": {
                    "EXACT_COLUMN_NAME_FROM_LAB": "value as shown"
                  }
                }
              ]
            }
            """;

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf"
    );

    private final ChatClient ocrAgent;
    private final SoilAnalysisWorker soilAnalysisWorker;

    public OcrWorker(@Qualifier("ocrAgent") ChatClient ocrAgent, SoilAnalysisWorker soilAnalysisWorker) {
        this.ocrAgent = ocrAgent;
        this.soilAnalysisWorker = soilAnalysisWorker;
    }

    public Flux<String> extractTextStream(String fileBase64, String mimeType, String userMessage) {
        if (fileBase64 == null || fileBase64.isEmpty()) {
            return Flux.error(new AiIntegrationException("Arquivo obrigatório para extração OCR"));
        }

        if (!ALLOWED_MIME_TYPES.contains(mimeType)) {
            return Flux.error(new AiIntegrationException(
                    "Formato não suportado: " + mimeType + ". Formatos aceitos: " + ALLOWED_MIME_TYPES));
        }

        byte[] fileBytes;
        try {
            fileBytes = Base64.getDecoder().decode(fileBase64);
        } catch (IllegalArgumentException e) {
            return Flux.error(new AiIntegrationException("Base64 inválido: " + e.getMessage(), e));
        }

        return extractRaw(fileBytes, mimeType)
                .filter(raw -> !raw.isBlank())
                .switchIfEmpty(Mono.error(new AiIntegrationException("Nenhum dado extraído do documento")))
                .flatMapMany(soilAnalysisWorker::normalizeStream);
    }

    private Mono<String> extractRaw(byte[] fileBytes, String mimeType) {
        return ocrAgent.prompt()
                .system(EXTRACTION_PROMPT)
                .user(u -> u
                        .text("Extract all data from this lab report.")
                        .media(new Media(MimeType.valueOf(mimeType), new ByteArrayResource(fileBytes))))
                .stream()
                .content()
                .collect(Collectors.joining())
                .onErrorMap(e -> !(e instanceof AiIntegrationException),
                        e -> new AiIntegrationException("Falha na extração Vision: " + e.getMessage(), e));
    }
}
```

**Step 4: Rodar os testes**

```bash
./mvnw test -pl . -Dtest=OcrWorkerTest -q 2>&1 | tail -8
```
Esperado: `Tests run: 5, Failures: 0, Errors: 0`.

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/application/worker/OcrWorker.java \
        src/test/java/com/safralogic/backend/modules/ai/application/worker/OcrWorkerTest.java
git commit -m "refactor(ai): rewrite OcrWorker with two-step pipeline and full input validation"
```

---

### Task 5: Verificação final

**Step 1: Compilar tudo**

```bash
./mvnw compile -q
```
Esperado: sem erros.

**Step 2: Rodar todos os testes**

```bash
./mvnw test -q 2>&1 | grep -E "Tests run:|BUILD"
```
Esperado: todos os testes passando, sem regressões.

**Step 3: Verificar git status**

```bash
git status
```
Esperado: working tree clean.
