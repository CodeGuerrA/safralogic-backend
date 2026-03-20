# Desnormalizar DiagnosticoItem — Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Remover enriquecimento do VisitApiMapper — gravar nome/tipo no VisitDiagnosticItem na criacao, mapper so copia campos.

**Architecture:** Desnormalizacao. Frontend busca AgriLibrary por nome, escolhe item (tem id/name/type), envia tudo no request. Backend persiste nome/tipo junto com agrilibraryId/nivel. Mapper vira mapeamento puro sem queries.

**Tech Stack:** Java 21, Spring Boot, MapStruct, JPA/Hibernate (ddl-auto=update), JUnit 5 + Mockito

---

### Task 1: Adicionar nome/tipo no DiagnosticoItemRequest

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/api/dto/request/DiagnosticoItemRequest.java`

**Step 1: Editar o record**

```java
package com.safralogic.backend.modules.visit.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Item de diagnóstico vinculado ao catálogo AgriLibrary")
public record DiagnosticoItemRequest(

                @NotNull @Schema(description = "ID do item no catálogo AgriLibrary", example = "42") Long agrilibraryId,

                @NotNull @Schema(description = "Nível de incidência", example = "SEVERO", allowableValues = {
                                "LEVE", "MODERADO", "SEVERO" }) SeverityLevel nivel,

                @NotBlank @Schema(description = "Nome do diagnóstico", example = "Lagarta-do-Cartucho") String nome,

                @Schema(description = "Tipo do diagnóstico", example = "PEST") String tipo) {
}
```

**Step 2: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/dto/request/DiagnosticoItemRequest.java
git commit -m "feat(visit): add nome/tipo fields to DiagnosticoItemRequest"
```

---

### Task 2: Adicionar nome/tipo no dominio

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/domain/entity/VisitDiagnosticItem.java`

**Step 1: Editar a entidade de dominio**

```java
package com.safralogic.backend.modules.visit.domain.entity;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import lombok.*;

/**
 * DOMAIN ENTITY: Item de diagnóstico vinculado ao catálogo AgriLibrary.
 * Representa a relação real com o item da biblioteca agrícola.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitDiagnosticItem {
    private Long id;
    private Long agrilibraryId;
    private SeverityLevel nivel;
    private String nome;
    private String tipo;

}
```

**Step 2: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/domain/entity/VisitDiagnosticItem.java
git commit -m "feat(visit): add nome/tipo fields to VisitDiagnosticItem domain entity"
```

---

### Task 3: Adicionar colunas no JPA entity

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/entity/VisitDiagnosticItemJpaEntity.java`

**Step 1: Editar a JPA entity**

```java
package com.safralogic.backend.modules.visit.infrastructure.repository.entity;

import jakarta.persistence.*;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import lombok.*;

/**
 * JPA ENTITY: Item de diagnóstico da visita.
 * Tabela de relacionamento entre visitas e biblioteca agrícola.
 */
@Entity
@Table(name = "visit_diagnostic_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitDiagnosticItemJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id", nullable = false)
    private VisitJpaEntity visit;

    @Column(name = "agrilibrary_id", nullable = false)
    private Long agrilibraryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel", nullable = false, length = 20)
    private SeverityLevel nivel;

    @Column(name = "nome", nullable = false)
    private String nome;

    @Column(name = "tipo", length = 20)
    private String tipo;
}
```

**Step 2: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/entity/VisitDiagnosticItemJpaEntity.java
git commit -m "feat(visit): add nome/tipo columns to VisitDiagnosticItemJpaEntity"
```

Nota: `ddl-auto=update` — Hibernate cria as colunas automaticamente.

---

### Task 4: Limpar VisitApiMapper — remover enriquecimento

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/api/mapper/VisitApiMapper.java`

**Step 1: Reescrever o mapper puro**

```java
package com.safralogic.backend.modules.visit.api.mapper;

import java.util.Collections;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticoItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

import lombok.RequiredArgsConstructor;

@Mapper(componentModel = "spring")
@RequiredArgsConstructor
public abstract class VisitApiMapper {

    protected final ObjectMapper objectMapper;

    @Mapping(target = "diagnosticos", source = "items")
    @Mapping(target = "fotos", source = "fotos", qualifiedByName = "jsonToFotoList")
    public abstract VisitResponse toResponse(Visit visit);

    protected abstract DiagnosticoItemResponse toItemResponse(VisitDiagnosticItem item);

    @Named("jsonToFotoList")
    protected List<String> jsonToFotoList(String json) {
        if (json == null || json.isBlank())
            return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
```

Nota: MapStruct mapeia `VisitDiagnosticItem.nome/tipo` → `DiagnosticoItemResponse.nome/tipo` automaticamente por nome. O `agrilibraryId` e `nivel` tambem batem. O campo `items` → `diagnosticos` e resolvido pelo `@Mapping(target = "diagnosticos", source = "items")`.

**Step 2: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/mapper/VisitApiMapper.java
git commit -m "refactor(visit): remove enrichment from VisitApiMapper — pure field mapping"
```

---

### Task 5: Atualizar Controller para passar nome/tipo

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java:64-66,133-135`

**Step 1: Editar createVisit (linha 66)**

De:
```java
.map(d -> new DiagnosticoItem(d.agrilibraryId(), null, null, d.nivel()))
```
Para:
```java
.map(d -> new DiagnosticoItem(d.agrilibraryId(), d.nome(), d.tipo(), d.nivel()))
```

**Step 2: Editar updateVisit (linha 135)**

De:
```java
.map(d -> new DiagnosticoItem(d.agrilibraryId(), null, null, d.nivel()))
```
Para:
```java
.map(d -> new DiagnosticoItem(d.agrilibraryId(), d.nome(), d.tipo(), d.nivel()))
```

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java
git commit -m "feat(visit): pass nome/tipo from request to domain DTO in controller"
```

---

### Task 6: Atualizar services para persistir nome/tipo

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/application/service/CreateVisitService.java:46-49`
- Modify: `src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java:42-45`

**Step 1: Editar CreateVisitService (linha 46-49)**

De:
```java
.map(d -> VisitDiagnosticItem.builder()
                .agrilibraryId(d.agrilibraryId())
                .nivel(d.nivel())
                .build())
```
Para:
```java
.map(d -> VisitDiagnosticItem.builder()
                .agrilibraryId(d.agrilibraryId())
                .nivel(d.nivel())
                .nome(d.nome())
                .tipo(d.tipo())
                .build())
```

**Step 2: Editar UpdateVisitService (linha 42-45)**

De:
```java
.map(d -> VisitDiagnosticItem.builder()
        .agrilibraryId(d.agrilibraryId())
        .nivel(d.nivel())
        .build())
```
Para:
```java
.map(d -> VisitDiagnosticItem.builder()
        .agrilibraryId(d.agrilibraryId())
        .nivel(d.nivel())
        .nome(d.nome())
        .tipo(d.tipo())
        .build())
```

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/application/service/CreateVisitService.java
git add src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java
git commit -m "feat(visit): persist nome/tipo in CreateVisitService and UpdateVisitService"
```

---

### Task 7: Atualizar teste do controller

**Files:**
- Modify: `src/test/java/com/safralogic/backend/modules/visit/api/controller/VisitControllerTest.java`

**Step 1: Ajustar construcao do CreateVisitRequest no teste (linha 39)**

O `DiagnosticoItemRequest` agora tem 4 campos. Ajustar qualquer lugar que constroi `List.of()` vazio — ja funciona sem mudanca. Mas se o teste construir `DiagnosticoItemRequest` explicitamente, adicionar `nome` e `tipo`.

**Step 2: Rodar testes**

Run: `./mvnw test -pl . -Dtest=VisitControllerTest -q`
Expected: PASS

**Step 3: Commit (se houve mudanca)**

```bash
git add src/test/java/com/safralogic/backend/modules/visit/api/controller/VisitControllerTest.java
git commit -m "test(visit): update VisitControllerTest for denormalized diagnostico items"
```

---

### Task 8: Rodar build completo e verificar

**Step 1: Build completo**

Run: `./mvnw clean compile -q`
Expected: BUILD SUCCESS

**Step 2: Rodar todos os testes**

Run: `./mvnw test -q`
Expected: BUILD SUCCESS

**Step 3: Commit final (se necessario)**

```bash
git commit -m "chore(visit): verify full build after diagnostico denormalization"
```

---

### Task 9: Limpar imports nao utilizados do FindAgriLibraryPort

**Files:**
- Verify: nenhum outro arquivo no modulo visit importa `FindAgriLibraryPort`

**Step 1: Buscar usos residuais**

Run: `grep -rn "FindAgriLibraryPort" src/main/java/com/safralogic/backend/modules/visit/`
Expected: nenhum resultado

**Step 2: Verificar que o mapper nao referencia mais**

O mapper reescrito na Task 4 ja removeu o import. Nada a fazer se a busca retornar vazio.
