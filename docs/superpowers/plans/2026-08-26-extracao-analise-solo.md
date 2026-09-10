# Extração da Análise de Solo — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Extrair os valores do laudo de análise de solo em PDF, persistir por profundidade e pré-preencher a calculadora agronômica, eliminando a redigitação manual.

**Architecture:** A extração roda de forma assíncrona após o upload, usando saída estruturada do Spring AI (`.entity(...)`) para obter um record tipado em vez de texto livre. Os valores são normalizados para unidades canônicas na fronteira, gravados em `soil_analysis_layers` (uma linha por profundidade) e reconferidos contra os índices SB/CTC/V%/m% que o próprio laudo declara. O payload bruto vai para `raw_extraction` (JSONB) em `soil_analyses`, absorvendo campos que variam entre laboratórios sem exigir migração.

**Tech Stack:** Java 21, Spring Boot 3.5.8, Spring AI 1.1.3 (`spring-ai-starter-model-anthropic`), PostgreSQL, Hibernate (`ddl-auto=update`, sem Flyway), MapStruct 1.6.3, JUnit 5 + AssertJ, React 19 + Vitest.

**Spec:** design aprovado em conversa (seções 1 e 2), resumido no cabeçalho acima. Não há arquivo de spec separado.

## Global Constraints

- **Não alterar `SoilSample`, `CationUnit` nem `ClayUnit`.** Estão testados e servem aos 3 cálculos existentes. A conversão mg/dm³ entra como código novo na fronteira da extração.
- **`BigDecimal` sempre**, criado de `String`/`valueOf`, nunca de `double`. Colunas `NUMERIC`, nunca `FLOAT`.
- **Toda `divide`/`setScale` com escala + `RoundingMode` explícitos.** Padrão `RoundingMode.HALF_EVEN`.
- **Desserialização do JSON do LLM com `USE_BIG_DECIMAL_FOR_FLOATS`.** Sem isso Jackson devolve `double` e o teor chega corrompido antes de qualquer conta.
- **Identificadores em inglês.** Nome de teste no padrão `methodUnderTest_state_result`, com substantivo de domínio em inglês e verbo em pt-BR (ex.: `convert_potassiumInMgDm3_retornaCmolc`).
- **Arquitetura hexagonal:** domínio sem anotação de framework; adapters implementam ports; nada de `@Entity` no domínio.
- **Multi-tenant:** todo acesso a análise passa pela validação de posse do talhão já existente (`findFieldService.execute(fieldId, userId)`).

---

### Task 1: `ocrAgent` com modelo atual

Sem isto nada funciona: o `ocrAgent` cai no modelo global `claude-3-haiku-20240307`, aposentado e incapaz de receber PDF.

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java:109-111`

**Interfaces:**
- Consumes: nada
- Produces: bean `ChatClient ocrAgent` com modelo que aceita `application/pdf`

- [ ] **Step 1: Aplicar o override, no mesmo padrão já usado no arquivo**

`AiConfig.java:146-147` já prova que este formato funciona nesta versão do Spring AI:

```java
@Bean
public ChatClient ocrAgent(ChatClient.Builder builder) {
    return builder
            .defaultOptions(AnthropicChatOptions.builder()
                    .model("claude-sonnet-4-6")
                    .build())
            .build();
}
```

- [ ] **Step 2: Compilar**

Run: `./mvnw -q compile`
Expected: BUILD SUCCESS

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/ai/infrastructure/config/AiConfig.java
git commit -m "fix(ai): ocrAgent passa a usar modelo que aceita PDF"
```

---

### Task 2: Conversão mg/dm³ → cmolc/dm³ por elemento

O fator muda por elemento, então não cabe no `CationUnit` (que tem um fator único). Código novo, na fronteira.

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/enums/ExchangeableCation.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/service/CationConcentrationConverter.java`
- Test: `src/test/java/com/safralogic/backend/modules/soilanalysis/domain/service/CationConcentrationConverterTest.java`

**Interfaces:**
- Produces: `CationConcentrationConverter.toCmolcPerDm3(BigDecimal value, ExchangeableCation cation, ReportedUnit unit)` → `BigDecimal`

- [ ] **Step 1: Escrever o teste que falha**

```java
class CationConcentrationConverterTest {

    private final CationConcentrationConverter converter = new CationConcentrationConverter();

    @Test
    void toCmolcPerDm3_potassiumInMgDm3_divideePorEquivalente() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("117"), ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("0.2992"));
    }

    @Test
    void toCmolcPerDm3_calciumInMgDm3_usaEquivalenteDoCalcio() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("501"), ExchangeableCation.CALCIUM, ReportedUnit.MG_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("2.5000"));
    }

    @Test
    void toCmolcPerDm3_cmolcDm3_devolveOMesmoValor() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("2.5"), ExchangeableCation.CALCIUM, ReportedUnit.CMOLC_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("2.5"));
    }

    @Test
    void toCmolcPerDm3_mmolcDm3_multiplicaPorUmDecimo() {
        BigDecimal resultado = converter.toCmolcPerDm3(
                new BigDecimal("25"), ExchangeableCation.CALCIUM, ReportedUnit.MMOLC_DM3);

        assertThat(resultado).isEqualByComparingTo(new BigDecimal("2.5"));
    }

    @Test
    void toCmolcPerDm3_nullValue_retornaNull() {
        assertThat(converter.toCmolcPerDm3(null, ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3))
                .isNull();
    }

    @Test
    void toCmolcPerDm3_negativeValue_lancaIllegalArgument() {
        assertThatThrownBy(() -> converter.toCmolcPerDm3(
                new BigDecimal("-1"), ExchangeableCation.POTASSIUM, ReportedUnit.MG_DM3))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 2: Rodar e confirmar que falha**

Run: `./mvnw -q test -Dtest=CationConcentrationConverterTest > /tmp/t2.out 2>&1; echo "exit=$?"`
Expected: falha de compilação — `ExchangeableCation` e `CationConcentrationConverter` não existem

- [ ] **Step 3: Criar o enum com os equivalentes**

```java
package com.safralogic.backend.modules.soilanalysis.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Peso equivalente de cada cátion trocável, usado para converter teor em
 * mg/dm3 para cmolc/dm3: valor / equivalente. Os números são massa molar
 * dividida pela valência, multiplicada por 10 (mg/dm3 -> cmolc/dm3).
 */
@Getter
@RequiredArgsConstructor
public enum ExchangeableCation {

    CALCIUM(new BigDecimal("200.4")),
    MAGNESIUM(new BigDecimal("121.5")),
    POTASSIUM(new BigDecimal("391.0")),
    SODIUM(new BigDecimal("230.0")),
    ALUMINUM(new BigDecimal("89.9"));

    private final BigDecimal milligramsPerCmolc;
}
```

- [ ] **Step 4: Criar a unidade informada pelo laudo**

```java
package com.safralogic.backend.modules.soilanalysis.domain.enums;

/** Unidade como o laudo reporta o teor, antes de qualquer normalização. */
public enum ReportedUnit {
    CMOLC_DM3,
    MMOLC_DM3,
    MG_DM3
}
```

- [ ] **Step 5: Implementar o conversor**

```java
package com.safralogic.backend.modules.soilanalysis.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;

/**
 * Converte o teor como o laudo informou para a unidade canônica do sistema
 * (cmolc/dm3). Fica na fronteira da extração de propósito: SoilSample e
 * CationUnit continuam intocados, e os três cálculos já testados não mudam.
 */
public class CationConcentrationConverter {

    private static final int SCALE = 4;
    private static final RoundingMode MODE = RoundingMode.HALF_EVEN;
    private static final BigDecimal MMOLC_TO_CMOLC = new BigDecimal("0.1");

    public BigDecimal toCmolcPerDm3(BigDecimal value, ExchangeableCation cation, ReportedUnit unit) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Teor não pode ser negativo: " + value);
        }
        return switch (unit) {
            case CMOLC_DM3 -> value;
            case MMOLC_DM3 -> value.multiply(MMOLC_TO_CMOLC);
            case MG_DM3 -> value.divide(cation.getMilligramsPerCmolc(), SCALE, MODE);
        };
    }
}
```

- [ ] **Step 6: Rodar e confirmar que passa**

Run: `./mvnw -q test -Dtest=CationConcentrationConverterTest > /tmp/t2.out 2>&1; echo "exit=$?"`
Expected: exit=0

- [ ] **Step 7: Registrar o bean**

Em `src/main/java/com/safralogic/backend/shared/config/bean/DomainServiceConfig.java`, seguindo o padrão dos calculadores já registrados ali:

```java
@Bean
public CationConcentrationConverter cationConcentrationConverter() {
    return new CationConcentrationConverter();
}
```

- [ ] **Step 8: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis/domain src/test/java/com/safralogic/backend/modules/soilanalysis src/main/java/com/safralogic/backend/shared/config/bean/DomainServiceConfig.java
git commit -m "feat(soilanalysis): converte teor em mg/dm3 para cmolc/dm3 por elemento"
```

---

### Task 3: Contrato tipado da extração

O record que o LLM preenche. É o schema que o Spring AI usa para forçar saída estruturada.

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/dto/ExtractedSoilReport.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/dto/ExtractedLayer.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/dto/ExtractedValue.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/port/SoilReportExtractionPort.java`

**Interfaces:**
- Consumes: `ReportedUnit` (Task 2)
- Produces: `SoilReportExtractionPort.extract(byte[] pdfBytes)` → `ExtractedSoilReport`; records `ExtractedSoilReport(String labName, String reportDate, String protocol, List<ExtractedLayer> layers)`, `ExtractedLayer(Integer depthFromCm, Integer depthToCm, ExtractedValue calcium, magnesium, potassium, sodium, aluminum, potentialAcidity, clay, phWater, organicMatter, phosphorus, BigDecimal declaredSumOfBases, declaredTotalCec, declaredBaseSaturation, declaredAluminumSaturation)`, `ExtractedValue(BigDecimal value, ReportedUnit unit)`

- [ ] **Step 1: Criar `ExtractedValue`**

```java
package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;

/** Um teor como o laudo informou: valor e unidade juntos, sem conversão. */
public record ExtractedValue(BigDecimal value, ReportedUnit unit) {
}
```

- [ ] **Step 2: Criar `ExtractedLayer`**

```java
package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

/** Uma profundidade de amostragem do laudo. */
public record ExtractedLayer(
        Integer depthFromCm,
        Integer depthToCm,
        ExtractedValue calcium,
        ExtractedValue magnesium,
        ExtractedValue potassium,
        ExtractedValue sodium,
        ExtractedValue aluminum,
        ExtractedValue potentialAcidity,
        ExtractedValue clay,
        BigDecimal phWater,
        BigDecimal organicMatter,
        BigDecimal phosphorus,
        BigDecimal declaredSumOfBases,
        BigDecimal declaredTotalCec,
        BigDecimal declaredBaseSaturation,
        BigDecimal declaredAluminumSaturation) {
}
```

- [ ] **Step 3: Criar `ExtractedSoilReport`**

```java
package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.util.List;

/** O laudo inteiro, como o modelo leu. */
public record ExtractedSoilReport(
        String labName,
        String reportDate,
        String protocol,
        List<ExtractedLayer> layers) {
}
```

- [ ] **Step 4: Criar o port**

```java
package com.safralogic.backend.modules.soilanalysis.domain.port;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;

/** Saída: lê um PDF de laudo e devolve os valores tipados. */
public interface SoilReportExtractionPort {

    ExtractedSoilReport extract(byte[] pdfBytes);
}
```

- [ ] **Step 5: Compilar e commitar**

Run: `./mvnw -q compile`
Expected: BUILD SUCCESS

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis/domain
git commit -m "feat(soilanalysis): contrato tipado da extração do laudo"
```

---

### Task 4: Adapter de extração via Spring AI

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/infrastructure/extraction/SpringAiSoilReportExtractionAdapter.java`
- Test: `src/test/java/com/safralogic/backend/modules/soilanalysis/infrastructure/extraction/SpringAiSoilReportExtractionAdapterTest.java`

**Interfaces:**
- Consumes: `SoilReportExtractionPort` (Task 3), bean `ChatClient ocrAgent` (Task 1)
- Produces: implementação do port

- [ ] **Step 1: Escrever o teste que falha (contrato, com ChatClient mockado)**

```java
@ExtendWith(MockitoExtension.class)
class SpringAiSoilReportExtractionAdapterTest {

    @Mock private ChatClient ocrAgent;

    @Test
    void extract_emptyPdf_lancaIllegalArgument() {
        SpringAiSoilReportExtractionAdapter adapter =
                new SpringAiSoilReportExtractionAdapter(ocrAgent);

        assertThatThrownBy(() -> adapter.extract(new byte[0]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vazio");
    }

    @Test
    void extract_nullPdf_lancaIllegalArgument() {
        SpringAiSoilReportExtractionAdapter adapter =
                new SpringAiSoilReportExtractionAdapter(ocrAgent);

        assertThatThrownBy(() -> adapter.extract(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 2: Rodar e confirmar que falha**

Run: `./mvnw -q test -Dtest=SpringAiSoilReportExtractionAdapterTest > /tmp/t4.out 2>&1; echo "exit=$?"`
Expected: falha de compilação — classe não existe

- [ ] **Step 3: Implementar o adapter**

```java
package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class SpringAiSoilReportExtractionAdapter implements SoilReportExtractionPort {

    private static final MimeType PDF = MimeType.valueOf("application/pdf");

    private static final String PROMPT = """
            You read Brazilian soil analysis lab reports and return their values.

            Rules:
            - Return one entry per sampling depth found in the report.
            - For every concentration, return the value EXACTLY as printed and the unit
              as printed (CMOLC_DM3, MMOLC_DM3 or MG_DM3). Never convert.
            - Clay may be reported in percent or g/kg; return the printed value and unit.
            - If the report prints the indices (SB, CTC/T, V%, m%), return them in the
              declared* fields. If it does not print them, leave those fields null.
            - Never invent a value. A field that is not in the report is null.
            """;

    private final ChatClient ocrAgent;

    public SpringAiSoilReportExtractionAdapter(@Qualifier("ocrAgent") ChatClient ocrAgent) {
        this.ocrAgent = ocrAgent;
    }

    @Override
    public ExtractedSoilReport extract(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF vazio: nada a extrair");
        }

        log.info("Extraindo laudo de solo: {} bytes", pdfBytes.length);

        try {
            return chamarModelo(pdfBytes);
        } catch (RuntimeException primeiraFalha) {
            // No Spring AI 1.1.3 o .entity() com Anthropic usa o BeanOutputConverter
            // baseado em PROMPT: o modelo e PEDIDO a devolver o schema, nao obrigado.
            // Uma retentativa cobre a nao-conformidade ocasional; se falhar de novo,
            // o servico marca a analise como FAILED e a UI oferece reprocessar.
            log.warn("Extracao fora do schema; tentando novamente: {}", primeiraFalha.getMessage());
            return chamarModelo(pdfBytes);
        }
    }

    private ExtractedSoilReport chamarModelo(byte[] pdfBytes) {
        return ocrAgent.prompt()
                .system(PROMPT)
                .user(u -> u
                        .text("Extract every sampling depth from this soil analysis report.")
                        .media(new Media(PDF, new ByteArrayResource(pdfBytes))))
                .call()
                .entity(ExtractedSoilReport.class);
    }
}
```

- [ ] **Step 4: Rodar e confirmar que passa**

Run: `./mvnw -q test -Dtest=SpringAiSoilReportExtractionAdapterTest > /tmp/t4.out 2>&1; echo "exit=$?"`
Expected: exit=0

- [ ] **Step 5: Garantir BigDecimal na desserialização**

Em `src/main/resources/application.properties`, junto das demais opções Jackson já presentes:

```properties
spring.jackson.deserialization.use-big-decimal-for-floats=true
```

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis/infrastructure src/test/java/com/safralogic/backend/modules/soilanalysis/infrastructure src/main/resources/application.properties
git commit -m "feat(soilanalysis): adapter de extração estruturada via Spring AI"
```

---

### Task 5: Persistência das camadas e do estado da extração

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/enums/ExtractionStatus.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/enums/ConsistencyStatus.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/entity/SoilAnalysisLayer.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/infrastructure/repository/entity/SoilAnalysisLayerJpaEntity.java`
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/infrastructure/repository/SoilAnalysisLayerRepository.java`
- Modify: `src/main/java/com/safralogic/backend/modules/soilanalysis/infrastructure/repository/entity/SoilAnalysisJpaEntity.java`
- Modify: `src/main/java/com/safralogic/backend/modules/soilanalysis/domain/entity/SoilAnalysis.java`

**Interfaces:**
- Produces: `SoilAnalysisLayerRepository.findAllBySoilAnalysisId(Long)`, `deleteAllBySoilAnalysisId(Long)`; campos novos em `SoilAnalysis`: `extractionStatus`, `extractedAt`, `extractionModel`, `rawExtraction`, `labName`

- [ ] **Step 1: Criar os enums de estado**

```java
package com.safralogic.backend.modules.soilanalysis.domain.enums;

public enum ExtractionStatus {
    PENDING,
    EXTRACTED,
    FAILED,
    REVIEWED
}
```

```java
package com.safralogic.backend.modules.soilanalysis.domain.enums;

/** Resultado da reconferência contra os índices declarados no laudo. */
public enum ConsistencyStatus {
    OK,
    DIVERGENT,
    NOT_POSSIBLE
}
```

- [ ] **Step 2: Criar a entidade JPA da camada**

```java
package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

import jakarta.persistence.*;

import lombok.*;

@Entity
@Table(name = "soil_analysis_layers", uniqueConstraints = @UniqueConstraint(
        name = "uk_soil_analysis_layer_depth",
        columnNames = { "soil_analysis_id", "depth_from_cm", "depth_to_cm" }))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SoilAnalysisLayerJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "soil_analysis_id", nullable = false)
    private Long soilAnalysisId;

    @Column(name = "depth_from_cm", nullable = false)
    private Integer depthFromCm;

    @Column(name = "depth_to_cm", nullable = false)
    private Integer depthToCm;

    // Todos em cmolc/dm3, já normalizados.
    @Column(name = "calcium", precision = 12, scale = 4)
    private BigDecimal calcium;

    @Column(name = "magnesium", precision = 12, scale = 4)
    private BigDecimal magnesium;

    @Column(name = "potassium", precision = 12, scale = 4)
    private BigDecimal potassium;

    @Column(name = "sodium", precision = 12, scale = 4)
    private BigDecimal sodium;

    @Column(name = "aluminum", precision = 12, scale = 4)
    private BigDecimal aluminum;

    @Column(name = "potential_acidity", precision = 12, scale = 4)
    private BigDecimal potentialAcidity;

    /** Argila sempre em %. */
    @Column(name = "clay_percent", precision = 6, scale = 3)
    private BigDecimal clayPercent;

    @Column(name = "ph_water", precision = 4, scale = 2)
    private BigDecimal phWater;

    @Column(name = "organic_matter", precision = 8, scale = 3)
    private BigDecimal organicMatter;

    @Column(name = "phosphorus", precision = 10, scale = 3)
    private BigDecimal phosphorus;

    @Enumerated(EnumType.STRING)
    @Column(name = "consistency_status", length = 20)
    private ConsistencyStatus consistencyStatus;

    @Column(name = "max_divergence_pct", precision = 8, scale = 3)
    private BigDecimal maxDivergencePct;
}
```

- [ ] **Step 3: Criar o repositório**

```java
package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;

public interface SoilAnalysisLayerRepository extends JpaRepository<SoilAnalysisLayerJpaEntity, Long> {

    List<SoilAnalysisLayerJpaEntity> findAllBySoilAnalysisId(Long soilAnalysisId);

    void deleteAllBySoilAnalysisId(Long soilAnalysisId);
}
```

- [ ] **Step 4: Acrescentar o estado da extração em `SoilAnalysisJpaEntity`**

Adicionar, mantendo os campos existentes intactos:

```java
    @Enumerated(EnumType.STRING)
    @Column(name = "extraction_status", length = 20)
    private ExtractionStatus extractionStatus;

    @Column(name = "extracted_at")
    private LocalDateTime extractedAt;

    @Column(name = "extraction_model", length = 60)
    private String extractionModel;

    @Column(name = "lab_name", length = 120)
    private String labName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_extraction", columnDefinition = "jsonb")
    private String rawExtraction;
```

- [ ] **Step 5: Espelhar os campos no domínio `SoilAnalysis`**

Adicionar `extractionStatus`, `extractedAt`, `extractionModel`, `labName`, `rawExtraction` ao POJO, sem anotação de framework.

- [ ] **Step 6: Subir a aplicação e conferir que o schema saiu**

> ⚠️ **Efeito colateral:** este passo **reconstrói e reinicia o backend** que está no ar. Combinar antes com o Carlos; a stack está de pé há dias.

Run: `docker compose up -d --build backend && sleep 45 && docker exec safralogic-postgres psql -U postgres -d safralogic -c "\d soil_analysis_layers"`
Expected: a tabela existe com a constraint `uk_soil_analysis_layer_depth`

- [ ] **Step 7: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis
git commit -m "feat(soilanalysis): persiste camadas do laudo e estado da extração"
```

---

### Task 6: Serviço de extração com reconferência

O coração da feature: orquestra PDF → extração → normalização → reconferência → gravação.

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/application/service/ExtractSoilAnalysisService.java`
- Test: `src/test/java/com/safralogic/backend/modules/soilanalysis/application/service/ExtractSoilAnalysisServiceTest.java`

**Interfaces:**
- Consumes: `SoilReportExtractionPort.extract` (Task 3/4), `CationConcentrationConverter.toCmolcPerDm3` (Task 2), `SoilFertilityIndicesCalculator.calculate(SoilSample)` (existente), `GetSoilAnalysisPdfService.execute(String objectKey)` (existente), `SoilAnalysisLayerRepository` (Task 5)
- Produces: `ExtractSoilAnalysisService.execute(Long soilAnalysisId)` → `void`

- [ ] **Step 1: Escrever o teste que falha**

```java
@ExtendWith(MockitoExtension.class)
class ExtractSoilAnalysisServiceTest {

    @Mock private SoilReportExtractionPort extractionPort;
    @Mock private SoilAnalysisLayerRepository layerRepository;
    @Mock private FindSoilAnalysisService findSoilAnalysisService;
    @Mock private GetSoilAnalysisPdfService getPdfService;
    @Mock private SoilAnalysisSavePort savePort;

    private ExtractSoilAnalysisService service;

    @BeforeEach
    void setUp() {
        service = new ExtractSoilAnalysisService(
                extractionPort, layerRepository, findSoilAnalysisService,
                getPdfService, savePort,
                new CationConcentrationConverter(),
                new SoilFertilityIndicesCalculator());
    }

    @Test
    void execute_potassiumInMgDm3_gravaEmCmolc() {
        prepararPdf();
        given(extractionPort.extract(any())).willReturn(laudoCom(
                new ExtractedValue(new BigDecimal("2.5"), ReportedUnit.CMOLC_DM3),   // Ca
                new ExtractedValue(new BigDecimal("1.2"), ReportedUnit.CMOLC_DM3),   // Mg
                new ExtractedValue(new BigDecimal("117"), ReportedUnit.MG_DM3),      // K
                new ExtractedValue(new BigDecimal("6.0"), ReportedUnit.CMOLC_DM3))); // H+Al

        service.execute(1L);

        ArgumentCaptor<List<SoilAnalysisLayerJpaEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(layerRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getPotassium())
                .isEqualByComparingTo(new BigDecimal("0.2992"));
    }

    @Test
    void execute_declaredIndicesMatch_marcaConsistencyOk() {
        prepararPdf();
        given(extractionPort.extract(any())).willReturn(laudoComIndicesDeclarados(
                new BigDecimal("4.0"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L);

        ArgumentCaptor<List<SoilAnalysisLayerJpaEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(layerRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getConsistencyStatus())
                .isEqualTo(ConsistencyStatus.OK);
    }

    @Test
    void execute_declaredIndicesDiverge_marcaConsistencyDivergent() {
        prepararPdf();
        given(extractionPort.extract(any())).willReturn(laudoComIndicesDeclarados(
                new BigDecimal("9.9"), new BigDecimal("10.0"), new BigDecimal("40.0")));

        service.execute(1L);

        ArgumentCaptor<List<SoilAnalysisLayerJpaEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(layerRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getConsistencyStatus())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
    }

    @Test
    void execute_noDeclaredIndices_marcaNotPossible() {
        prepararPdf();
        given(extractionPort.extract(any())).willReturn(laudoSemIndices());

        service.execute(1L);

        ArgumentCaptor<List<SoilAnalysisLayerJpaEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(layerRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getConsistencyStatus())
                .isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
    }

    @Test
    void execute_layerWithoutPotassium_naoLancaEMarcaNotPossible() {
        // SoilSample valida no construtor: requirePresentAndNotNegative(potassium).
        // Montar a amostra para reconferir um laudo incompleto explodiria e derrubaria
        // a camada inteira. A camada tem de ser gravada mesmo assim.
        prepararPdf();
        given(extractionPort.extract(any())).willReturn(laudoSemPotassio());

        service.execute(1L);

        ArgumentCaptor<List<SoilAnalysisLayerJpaEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(layerRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getConsistencyStatus())
                .isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
    }

    @Test
    void execute_extractionThrows_marcaAnaliseComoFailed() {
        prepararPdf();
        given(extractionPort.extract(any())).willThrow(new RuntimeException("modelo fora do ar"));

        service.execute(1L);

        ArgumentCaptor<SoilAnalysis> captor = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
    }

    @Test
    void execute_reprocessing_apagaCamadasAntigasAntesDeGravar() {
        prepararPdf();
        given(extractionPort.extract(any())).willReturn(laudoSemIndices());

        service.execute(1L);

        InOrder ordem = inOrder(layerRepository);
        ordem.verify(layerRepository).deleteAllBySoilAnalysisId(1L);
        ordem.verify(layerRepository).saveAll(anyList());
    }
}
```

- [ ] **Step 2: Rodar e confirmar que falha**

Run: `./mvnw -q test -Dtest=ExtractSoilAnalysisServiceTest > /tmp/t6.out 2>&1; echo "exit=$?"`
Expected: falha de compilação — `ExtractSoilAnalysisService` não existe

- [ ] **Step 3: Implementar o serviço**

Regras que o código precisa cumprir, todas cobertas pelos testes acima:
- busca a análise e o PDF pelo `objectKey`;
- chama o port de extração;
- para cada camada, converte cada cátion com `CationConcentrationConverter` e a argila para %;
- só tenta reconferir se Ca, Mg, K e H+Al vieram todos preenchidos; faltando qualquer um, grava a camada com `NOT_POSSIBLE` e segue (nunca deixa a validação do `SoilSample` derrubar a extração);
- monta um `SoilSample` com os valores já em cmolc/dm3 e `CationUnit.CMOLC_DM3`, chama `SoilFertilityIndicesCalculator.calculate` e compara com os `declared*` quando existirem. A tolerância é constante nomeada `TOLERANCIA_RELATIVA = new BigDecimal("0.05")` — **critério nosso, não norma**: 5% absorve o arredondamento com que o laboratório imprime os índices sem deixar passar erro de leitura, que erra por ordem de grandeza. Acima disso, `DIVERGENT`;
- `deleteAllBySoilAnalysisId` antes de `saveAll` (idempotência do reprocessamento);
- grava `rawExtraction` como JSON, `extractionStatus = EXTRACTED`, `extractedAt`, `extractionModel`;
- qualquer exceção da extração vira `extractionStatus = FAILED` sem propagar (o disparo é assíncrono e não deve derrubar nada).

- [ ] **Step 4: Rodar e confirmar que passa**

Run: `./mvnw -q test -Dtest=ExtractSoilAnalysisServiceTest > /tmp/t6.out 2>&1; echo "exit=$?"`
Expected: exit=0

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis/application src/test/java/com/safralogic/backend/modules/soilanalysis/application
git commit -m "feat(soilanalysis): extrai, normaliza e reconfere o laudo contra os índices declarados"
```

---

### Task 7: Disparo após o upload e reprocessamento manual

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/soilanalysis/application/service/UploadSoilAnalysisService.java:66`
- Modify: `src/main/java/com/safralogic/backend/modules/soilanalysis/api/controller/SoilAnalysisController.java`

**Interfaces:**
- Consumes: `ExtractSoilAnalysisService.execute(Long)` (Task 6)
- Produces: `POST /api/v1/soil-analyses/{id}/extract` → 202 Accepted

- [ ] **Step 1: Marcar `PENDING` na criação e disparar após o commit**

Em `UploadSoilAnalysisService`, o builder passa a incluir `.extractionStatus(ExtractionStatus.PENDING)`; após `savePort.save`, publicar um evento de aplicação com o id salvo. Um listener `@TransactionalEventListener(phase = AFTER_COMMIT)` anotado com `@Async` chama `ExtractSoilAnalysisService.execute`.

Não há outbox de propósito: a extração é reconstruível do PDF e a análise fica visivelmente em `PENDING`, com endpoint de reprocessar.

- [ ] **Step 2: Expor o reprocessamento**

```java
@PostMapping("/{id}/extract")
@ResponseStatus(HttpStatus.ACCEPTED)
public void reextract(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
    extractSoilAnalysisService.execute(id);
}
```

- [ ] **Step 3: Habilitar `@Async`**

Conferir se já existe `@EnableAsync` na aplicação; se não houver, adicionar numa `@Configuration` do `shared/config`.

Run: `grep -rn "EnableAsync" src/main/java | head`

- [ ] **Step 4: Rodar a suíte inteira**

Run: `./mvnw -q test > /tmp/t7.out 2>&1; echo "exit=$?"`
Expected: exit=0

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis
git commit -m "feat(soilanalysis): dispara extração após upload e expõe reprocessamento"
```

---

### Task 8: Expor as camadas para a calculadora

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/soilanalysis/api/dto/response/SoilAnalysisLayerResponse.java`
- Modify: `src/main/java/com/safralogic/backend/modules/soilanalysis/api/controller/SoilAnalysisController.java`
- Modify: `src/main/java/com/safralogic/backend/modules/soilanalysis/api/dto/response/SoilAnalysisResponse.java`

**Interfaces:**
- Produces: `GET /api/v1/soil-analyses/{id}/layers` → `List<SoilAnalysisLayerResponse>`; `SoilAnalysisResponse` ganha `extractionStatus`

- [ ] **Step 1: Criar o DTO de resposta da camada**

Campos: `depthFromCm`, `depthToCm`, `calcium`, `magnesium`, `potassium`, `sodium`, `aluminum`, `potentialAcidity`, `clayPercent`, `phWater`, `organicMatter`, `phosphorus`, `consistencyStatus`, `maxDivergencePct`. Todos `BigDecimal`, exceto profundidades (`Integer`) e status (`String`).

- [ ] **Step 2: Expor o endpoint, carregando as camadas numa consulta só**

`findAllBySoilAnalysisId` já traz tudo em uma query — sem N+1. A listagem de análises por talhão **não** carrega camadas, só o `extractionStatus`.

- [ ] **Step 3: Rodar a suíte e commitar**

Run: `./mvnw -q test > /tmp/t8.out 2>&1; echo "exit=$?"`
Expected: exit=0

```bash
git add src/main/java/com/safralogic/backend/modules/soilanalysis/api
git commit -m "feat(soilanalysis): expõe camadas extraídas e status da extração"
```

---

### Task 9: Calculadora pré-preenchida no frontend

**Files:**
- Modify: `src/api/tipos.ts`, `src/api/recursos.ts`
- Modify: `src/features/talhoes/calculadora/CalculadoraAgronomicaDialog.tsx`
- Modify: `src/features/talhoes/calculadora/CamposAmostraSolo.tsx`
- Test: `src/features/talhoes/calculadora/CamposAmostraSolo.test.tsx`

**Interfaces:**
- Consumes: `GET /api/v1/soil-analyses/{id}/layers` (Task 8)

- [ ] **Step 1: Escrever o teste que falha**

Teste com Testing Library: dado um talhão com uma análise `EXTRACTED` de duas camadas, ao escolher a análise no seletor os campos de Ca/Mg/K/H+Al aparecem preenchidos com os valores da camada 0–20, e um rótulo indica de qual laudo vieram.

- [ ] **Step 2: Implementar**

Seletor de análise no topo do formulário; ao escolher, preenche os campos e marca visualmente a origem. Campo editado pelo usuário perde a marca de "vindo do laudo". Sem análise extraída, o formulário abre vazio — o fluxo de hoje continua intacto.

Carregar as skills `frontend-design` e `ui-ux-pro-max` antes de escrever a UI.

- [ ] **Step 3: Rodar os testes do frontend**

Run: `cd ../safralogic-frontend && npm test > /tmp/t9.out 2>&1; echo "exit=$?"`
Expected: exit=0

- [ ] **Step 4: Commit**

```bash
git add src/
git commit -m "feat(calculadora): pré-preenche a amostra a partir da análise extraída"
```

---

## Verificação final (E2E na stack real)

- [ ] Subir a stack, enviar um PDF de laudo real pelo frontend
- [ ] Conferir no banco que `soil_analysis_layers` recebeu uma linha por profundidade
- [ ] Conferir que `consistency_status` ficou `OK` num laudo que declara SB/CTC/V%
- [ ] Abrir a calculadora e confirmar o pré-preenchimento
- [ ] Conferir que um laudo com K em mg/dm³ produziu valor em cmolc/dm³ (e não ~400× maior)
- [ ] Apagar os dados de teste ao final

---

## Evolução possível (fora deste plano)

A doc oficial da Anthropic no Spring AI cita a **Citations API**, com suporte a PDF nos modelos Claude 4:
ela permitiria que cada valor extraído apontasse **onde no laudo** foi lido. É exatamente o argumento de
rastreabilidade do TCC, mas não entra agora — YAGNI. Fica registrado para quando a extração básica estiver
rodando.
