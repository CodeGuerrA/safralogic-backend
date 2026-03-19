# Visit Module Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Implementar o módulo completo de Visitas Técnicas (Visit) com CRUD, finalização, upload de fotos e vínculo com AgriLibrary para diagnósticos.

**Architecture:** Hexagonal com domain entity pura, ports segregados, facade, adapters JPA + MinIO. Diagnosticos são desnormalizados do AgriLibrary (busca por nome, envia agrilibraryId + nivel, backend busca nome+tipo e serializa JSON). Soft delete via `active` boolean + `@SQLRestriction`.

**Tech Stack:** Java 17, Spring Boot 3, JPA/Hibernate, MapStruct, Lombok, Jackson ObjectMapper, MinIO, JUnit 5, Mockito, AssertJ

---

## Referências rápidas

- Base package: `com.safralogic.backend.modules.visit`
- Test base: `src/test/java/com/safralogic/backend/modules/visit`
- Padrão de service test: `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks`
- Padrão de controller test: igual ao service test — sem `@SpringBootTest`
- Comando de teste: `./mvnw test -Dtest=NomeDaClasse -q`
- Comando build: `./mvnw compile -q`
- Design doc: `docs/plans/2026-03-19-visit-module-design.md`

---

## Task 1: Domain — Enums, Entity, Ports e DTOs

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/enums/VisitStatus.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/enums/VisitErrorCode.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/entity/Visit.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/dto/DiagnosticoItem.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/dto/CreateVisitDomainRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/dto/UpdateVisitDomainRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/dto/FinalizeVisitDomainRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/port/VisitSavePort.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/port/VisitFindPort.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/domain/port/VisitListPort.java`

**Step 1: Criar VisitStatus**

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/enums/VisitStatus.java
package com.safralogic.backend.modules.visit.domain.enums;

public enum VisitStatus {
    OPEN,
    FINALIZED
}
```

**Step 2: Criar VisitErrorCode**

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/enums/VisitErrorCode.java
package com.safralogic.backend.modules.visit.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum VisitErrorCode {

    VISIT_NOT_FOUND("visit.not-found"),
    VISIT_NO_ACTIVE_CYCLE("visit.no-active-cycle"),
    VISIT_ALREADY_FINALIZED("visit.already-finalized"),
    VISIT_AGRILIBRARY_ITEM_NOT_FOUND("visit.agrilibrary-item-not-found"),
    VISIT_CREATE_FAILED("visit.create-failed"),
    VISIT_READ_FAILED("visit.read-failed"),
    VISIT_UPDATE_FAILED("visit.update-failed"),
    VISIT_PHOTO_UPLOAD_FAILED("visit.photo-upload-failed");

    private final String messageKey;
}
```

**Step 3: Criar DiagnosticoItem**

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/dto/DiagnosticoItem.java
package com.safralogic.backend.modules.visit.domain.dto;

public record DiagnosticoItem(
        Long agrilibraryId,
        String nome,
        String tipo,
        String nivel
) {}
```

**Step 4: Criar Visit (domain entity)**

> ATENÇÃO: NÃO usar `finalize()` — é método reservado do Java. Usar `finish()`.

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/entity/Visit.java
package com.safralogic.backend.modules.visit.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Visit {

    private Long id;
    private Long fieldId;
    private Long cycleId;
    private String title;
    private LocalDate date;
    private LocalTime horaInicio;
    private LocalTime horaFim;
    private String diagnostico;
    private String atividades;
    private String diagnosticos;
    private String proximasEtapas;
    private String fotos;
    private String usuarioId;

    @Builder.Default
    private VisitStatus status = VisitStatus.OPEN;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = LocalDateTime.now();
    }

    public void finish() {
        this.status = VisitStatus.FINALIZED;
        this.horaFim = LocalTime.now();
    }
}
```

**Step 5: Criar Domain DTOs**

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/dto/CreateVisitDomainRequest.java
package com.safralogic.backend.modules.visit.domain.dto;

import java.time.LocalDate;
import java.util.List;

public record CreateVisitDomainRequest(
        Long fieldId,
        String usuarioId,
        String title,
        LocalDate date,
        String diagnostico,
        String atividades,
        List<DiagnosticoItem> diagnosticos,
        String proximasEtapas
) {}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/dto/UpdateVisitDomainRequest.java
package com.safralogic.backend.modules.visit.domain.dto;

import java.util.List;

public record UpdateVisitDomainRequest(
        Long id,
        String title,
        String diagnostico,
        String atividades,
        List<DiagnosticoItem> diagnosticos,
        String proximasEtapas
) {}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/dto/FinalizeVisitDomainRequest.java
package com.safralogic.backend.modules.visit.domain.dto;

public record FinalizeVisitDomainRequest(Long visitId) {}
```

**Step 6: Criar Ports**

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/port/VisitSavePort.java
package com.safralogic.backend.modules.visit.domain.port;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitSavePort {
    Visit save(Visit visit);
}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/port/VisitFindPort.java
package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitFindPort {
    Optional<Visit> findById(Long id);
}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/domain/port/VisitListPort.java
package com.safralogic.backend.modules.visit.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitListPort {
    Page<Visit> findAllByFieldId(Long fieldId, Pageable pageable);
}
```

**Step 7: Compilar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS sem erros.

**Step 8: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/domain/
git commit -m "feat(visit): add domain layer — entity, enums, ports and DTOs"
```

---

## Task 2: Application Exceptions

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/exception/VisitBusinessException.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/exception/VisitNotFoundException.java`

**Step 1: Criar VisitBusinessException**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/exception/VisitBusinessException.java
package com.safralogic.backend.modules.visit.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class VisitBusinessException extends BusinessException {

    private final VisitErrorCode visitErrorCode;

    private static HttpStatus resolveStatus(VisitErrorCode code) {
        return switch (code) {
            case VISIT_NO_ACTIVE_CYCLE -> HttpStatus.UNPROCESSABLE_ENTITY;
            case VISIT_ALREADY_FINALIZED -> HttpStatus.CONFLICT;
            case VISIT_AGRILIBRARY_ITEM_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case VISIT_CREATE_FAILED, VISIT_READ_FAILED,
                 VISIT_UPDATE_FAILED, VISIT_PHOTO_UPLOAD_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    public VisitBusinessException(VisitErrorCode code, String message) {
        super(code.getMessageKey(), message, resolveStatus(code));
        this.visitErrorCode = code;
    }

    public VisitBusinessException(VisitErrorCode code, String message, Throwable cause) {
        super(code.getMessageKey(), message, cause, resolveStatus(code));
        this.visitErrorCode = code;
    }
}
```

**Step 2: Criar VisitNotFoundException**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/exception/VisitNotFoundException.java
package com.safralogic.backend.modules.visit.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class VisitNotFoundException extends BusinessException {

    private final Long visitId;

    public VisitNotFoundException(Long visitId) {
        super(VisitErrorCode.VISIT_NOT_FOUND.getMessageKey(),
                "Visita não encontrada: id=" + visitId,
                HttpStatus.NOT_FOUND);
        this.visitId = visitId;
        if (visitId != null) {
            addMetadata("visitId", visitId);
        }
    }
}
```

**Step 3: Compilar e commitar**

```bash
./mvnw compile -q
git add src/main/java/com/safralogic/backend/modules/visit/application/exception/
git commit -m "feat(visit): add application exceptions"
```

---

## Task 3: CreateVisitService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/CreateVisitService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/CreateVisitServiceTest.java`

**Step 1: Escrever o teste (RED)**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/CreateVisitServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class CreateVisitServiceTest {

    @Mock private VisitSavePort savePort;
    @Mock private FieldFindPort fieldFindPort;
    @Mock private CycleFindPort cycleFindPort;
    @Mock private FindAgriLibraryPort agriLibraryPort;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private CreateVisitService service;

    private final String USER_ID = "user-uuid-123";

    @Test
    void should_createVisit_with_OPEN_status_and_horaInicio_when_fieldAndCycleExist() throws Exception {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Monitoramento V4", LocalDate.now(),
                "Diagnóstico geral", "Avaliação feita", List.of(), "Reavaliar em 7 dias");

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(objectMapper.writeValueAsString(any())).thenReturn("[]");
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request);

        assertThat(result.getStatus()).isEqualTo(VisitStatus.OPEN);
        assertThat(result.getCycleId()).isEqualTo(10L);
        assertThat(result.getHoraInicio()).isNotNull();
        assertThat(result.isActive()).isTrue();
        verify(savePort).save(any(Visit.class));
    }

    @Test
    void should_throw_FieldNotFoundException_when_field_not_found() {
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                99L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(), null);

        when(fieldFindPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_VisitBusinessException_VISIT_NO_ACTIVE_CYCLE_when_no_active_cycle() {
        Field field = Field.builder().id(1L).build();
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());

        assertThrows(VisitBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_VisitBusinessException_when_agrilibrary_item_not_found() {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        DiagnosticoItem diagRequest = new DiagnosticoItem(42L, null, null, "ALTO");
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(diagRequest), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(agriLibraryPort.findByIdAndUserId(42L, USER_ID)).thenReturn(Optional.empty());

        assertThrows(VisitBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_denormalize_nome_and_tipo_from_agrilibrary() throws Exception {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        AgriculturalLibrary agriItem = new AgriculturalLibrary();
        agriItem.setId(42L);
        agriItem.setName("Lagarta-do-cartucho");
        agriItem.setType(AgriculturalLibraryType.PEST);

        DiagnosticoItem diagRequest = new DiagnosticoItem(42L, null, null, "ALTO");
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(diagRequest), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(agriLibraryPort.findByIdAndUserId(42L, USER_ID)).thenReturn(Optional.of(agriItem));
        when(objectMapper.writeValueAsString(any())).thenReturn("[{\"agrilibraryId\":42,\"nome\":\"Lagarta-do-cartucho\",\"tipo\":\"PEST\",\"nivel\":\"ALTO\"}]");
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request);

        assertThat(result.getDiagnosticos()).contains("Lagarta-do-cartucho");
        verify(agriLibraryPort).findByIdAndUserId(42L, USER_ID);
    }
}
```

**Step 2: Rodar o teste — verificar FAIL**

```bash
./mvnw test -Dtest=CreateVisitServiceTest -q
```
Expected: FAIL com "class not found" ou similar.

**Step 3: Implementar CreateVisitService**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/CreateVisitService.java
package com.safralogic.backend.modules.visit.application.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateVisitService {

    private final VisitSavePort savePort;
    private final FieldFindPort fieldFindPort;
    private final CycleFindPort cycleFindPort;
    private final FindAgriLibraryPort agriLibraryPort;
    private final ObjectMapper objectMapper;

    public Visit execute(CreateVisitDomainRequest request) {
        log.info("Criando visita: fieldId={}, usuarioId={}", request.fieldId(), request.usuarioId());

        fieldFindPort.findById(request.fieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", request.fieldId()));

        Cycle cycle = cycleFindPort.findActiveByFieldId(request.fieldId())
                .orElseThrow(() -> new VisitBusinessException(VisitErrorCode.VISIT_NO_ACTIVE_CYCLE,
                        "Nenhum ciclo ativo para o talhão: fieldId=" + request.fieldId()));

        String diagnosticosJson = serializeDiagnosticos(request.diagnosticos(), request.usuarioId());

        Visit visit = Visit.builder()
                .fieldId(request.fieldId())
                .cycleId(cycle.getId())
                .usuarioId(request.usuarioId())
                .title(request.title())
                .date(request.date())
                .horaInicio(LocalTime.now())
                .diagnostico(request.diagnostico())
                .atividades(request.atividades())
                .diagnosticos(diagnosticosJson)
                .proximasEtapas(request.proximasEtapas())
                .status(VisitStatus.OPEN)
                .build();

        Visit saved = savePort.save(visit);
        log.info("Visita criada: id={}, fieldId={}", saved.getId(), saved.getFieldId());
        return saved;
    }

    private String serializeDiagnosticos(List<DiagnosticoItem> items, String usuarioId) {
        if (items == null || items.isEmpty()) {
            return "[]";
        }

        List<DiagnosticoItem> denormalized = new ArrayList<>();
        for (DiagnosticoItem item : items) {
            AgriculturalLibrary agriItem = agriLibraryPort.findByIdAndUserId(item.agrilibraryId(), usuarioId)
                    .orElseThrow(() -> new VisitBusinessException(
                            VisitErrorCode.VISIT_AGRILIBRARY_ITEM_NOT_FOUND,
                            "Item da biblioteca não encontrado: id=" + item.agrilibraryId()));
            denormalized.add(new DiagnosticoItem(
                    item.agrilibraryId(),
                    agriItem.getName(),
                    agriItem.getType().name(),
                    item.nivel()));
        }

        try {
            return objectMapper.writeValueAsString(denormalized);
        } catch (JsonProcessingException e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_CREATE_FAILED,
                    "Erro ao serializar diagnósticos", e);
        }
    }
}
```

**Step 4: Rodar o teste — verificar PASS**

```bash
./mvnw test -Dtest=CreateVisitServiceTest -q
```
Expected: BUILD SUCCESS, 5 tests passing.

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/application/service/CreateVisitService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/CreateVisitServiceTest.java
git commit -m "feat(visit): add CreateVisitService with AgriLibrary denormalization"
```

---

## Task 4: FinalizeVisitService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/FinalizeVisitService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/FinalizeVisitServiceTest.java`

**Step 1: Escrever o teste (RED)**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/FinalizeVisitServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class FinalizeVisitServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;

    @InjectMocks
    private FinalizeVisitService service;

    @Test
    void should_finalize_visit_and_set_horaFim() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(new FinalizeVisitDomainRequest(1L));

        assertThat(result.getStatus()).isEqualTo(VisitStatus.FINALIZED);
        assertThat(result.getHoraFim()).isNotNull();
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class,
                () -> service.execute(new FinalizeVisitDomainRequest(99L)));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_VisitBusinessException_when_already_finalized() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.FINALIZED).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(visit));

        assertThrows(VisitBusinessException.class,
                () -> service.execute(new FinalizeVisitDomainRequest(1L)));
        verify(savePort, never()).save(any());
    }
}
```

**Step 2: Rodar — verificar FAIL**

```bash
./mvnw test -Dtest=FinalizeVisitServiceTest -q
```

**Step 3: Implementar FinalizeVisitService**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/FinalizeVisitService.java
package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinalizeVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;

    public Visit execute(FinalizeVisitDomainRequest request) {
        log.info("Finalizando visita: id={}", request.visitId());

        Visit visit = findPort.findById(request.visitId())
                .orElseThrow(() -> new VisitNotFoundException(request.visitId()));

        if (visit.getStatus() == VisitStatus.FINALIZED) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_ALREADY_FINALIZED,
                    "Visita já finalizada: id=" + request.visitId());
        }

        visit.finish();

        Visit saved = savePort.save(visit);
        log.info("Visita finalizada: id={}, horaFim={}", saved.getId(), saved.getHoraFim());
        return saved;
    }
}
```

**Step 4: Rodar — verificar PASS**

```bash
./mvnw test -Dtest=FinalizeVisitServiceTest -q
```

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/application/service/FinalizeVisitService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/FinalizeVisitServiceTest.java
git commit -m "feat(visit): add FinalizeVisitService"
```

---

## Task 5: FindVisitService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/FindVisitService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/FindVisitServiceTest.java`

**Step 1: Teste**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/FindVisitServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;

@ExtendWith(MockitoExtension.class)
class FindVisitServiceTest {

    @Mock private VisitFindPort findPort;

    @InjectMocks
    private FindVisitService service;

    @Test
    void should_return_visit_when_found() {
        Visit visit = Visit.builder().id(1L).title("Monitoramento").build();
        when(findPort.findById(1L)).thenReturn(Optional.of(visit));

        Visit result = service.execute(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L));
    }
}
```

**Step 2: Implementar**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/FindVisitService.java
package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindVisitService {

    private final VisitFindPort findPort;

    public Visit execute(Long id) {
        log.debug("Buscando visita: id={}", id);
        return findPort.findById(id)
                .orElseThrow(() -> new VisitNotFoundException(id));
    }
}
```

**Step 3: Rodar, verificar PASS, commitar**

```bash
./mvnw test -Dtest=FindVisitServiceTest -q
git add src/main/java/com/safralogic/backend/modules/visit/application/service/FindVisitService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/FindVisitServiceTest.java
git commit -m "feat(visit): add FindVisitService"
```

---

## Task 6: ListVisitsService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/ListVisitsService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/ListVisitsServiceTest.java`

**Step 1: Teste**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/ListVisitsServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;

@ExtendWith(MockitoExtension.class)
class ListVisitsServiceTest {

    @Mock private VisitListPort listPort;

    @InjectMocks
    private ListVisitsService service;

    @Test
    void should_return_page_of_visits_for_field() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Visit> page = new PageImpl<>(List.of(Visit.builder().id(1L).fieldId(5L).build()));

        when(listPort.findAllByFieldId(5L, pageable)).thenReturn(page);

        Page<Visit> result = service.execute(5L, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getFieldId()).isEqualTo(5L);
    }

    @Test
    void should_return_empty_page_when_no_visits() {
        Pageable pageable = PageRequest.of(0, 20);
        when(listPort.findAllByFieldId(5L, pageable)).thenReturn(Page.empty());

        Page<Visit> result = service.execute(5L, pageable);

        assertThat(result.isEmpty()).isTrue();
    }
}
```

**Step 2: Implementar**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/ListVisitsService.java
package com.safralogic.backend.modules.visit.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListVisitsService {

    private final VisitListPort listPort;

    public Page<Visit> execute(Long fieldId, Pageable pageable) {
        log.debug("Listando visitas: fieldId={}, page={}", fieldId, pageable.getPageNumber());
        return listPort.findAllByFieldId(fieldId, pageable);
    }
}
```

**Step 3: Rodar, verificar PASS, commitar**

```bash
./mvnw test -Dtest=ListVisitsServiceTest -q
git add src/main/java/com/safralogic/backend/modules/visit/application/service/ListVisitsService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/ListVisitsServiceTest.java
git commit -m "feat(visit): add ListVisitsService with pagination"
```

---

## Task 7: UpdateVisitService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitServiceTest.java`

**Step 1: Teste**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class UpdateVisitServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;
    @Mock private FindAgriLibraryPort agriLibraryPort;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private UpdateVisitService service;

    private final String USER_ID = "user-uuid-123";

    @Test
    void should_update_only_provided_fields() {
        Visit visit = Visit.builder().id(1L).title("Original").diagnostico("Old").build();
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(1L, "Updated", null, null, null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request, USER_ID);

        assertThat(result.getTitle()).isEqualTo("Updated");
        assertThat(result.getDiagnostico()).isEqualTo("Old");
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class,
                () -> service.execute(new UpdateVisitDomainRequest(99L, null, null, null, null, null), USER_ID));
    }

    @Test
    void should_update_diagnosticos_with_denormalization() throws Exception {
        Visit visit = Visit.builder().id(1L).title("Visita").build();
        AgriculturalLibrary agriItem = new AgriculturalLibrary();
        agriItem.setId(5L);
        agriItem.setName("Ferrugem");
        agriItem.setType(AgriculturalLibraryType.DISEASE);

        DiagnosticoItem diagItem = new DiagnosticoItem(5L, null, null, "MEDIO");
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(1L, null, null, null, List.of(diagItem), null);

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(agriLibraryPort.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.of(agriItem));
        when(objectMapper.writeValueAsString(any())).thenReturn("[{\"nome\":\"Ferrugem\"}]");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request, USER_ID);

        assertThat(result.getDiagnosticos()).contains("Ferrugem");
    }
}
```

**Step 2: Implementar**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java
package com.safralogic.backend.modules.visit.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final FindAgriLibraryPort agriLibraryPort;
    private final ObjectMapper objectMapper;

    public Visit execute(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = findPort.findById(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        if (request.title() != null) visit.setTitle(request.title());
        if (request.diagnostico() != null) visit.setDiagnostico(request.diagnostico());
        if (request.atividades() != null) visit.setAtividades(request.atividades());
        if (request.proximasEtapas() != null) visit.setProximasEtapas(request.proximasEtapas());

        if (request.diagnosticos() != null) {
            visit.setDiagnosticos(serializeDiagnosticos(request.diagnosticos(), usuarioId));
        }

        Visit saved = savePort.save(visit);
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }

    private String serializeDiagnosticos(List<DiagnosticoItem> items, String usuarioId) {
        List<DiagnosticoItem> denormalized = new ArrayList<>();
        for (DiagnosticoItem item : items) {
            AgriculturalLibrary agriItem = agriLibraryPort.findByIdAndUserId(item.agrilibraryId(), usuarioId)
                    .orElseThrow(() -> new VisitBusinessException(
                            VisitErrorCode.VISIT_AGRILIBRARY_ITEM_NOT_FOUND,
                            "Item não encontrado: id=" + item.agrilibraryId()));
            denormalized.add(new DiagnosticoItem(
                    item.agrilibraryId(),
                    agriItem.getName(),
                    agriItem.getType().name(),
                    item.nivel()));
        }
        try {
            return objectMapper.writeValueAsString(denormalized);
        } catch (JsonProcessingException e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_UPDATE_FAILED,
                    "Erro ao serializar diagnósticos", e);
        }
    }
}
```

**Step 3: Rodar, verificar PASS, commitar**

```bash
./mvnw test -Dtest=UpdateVisitServiceTest -q
git add src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitServiceTest.java
git commit -m "feat(visit): add UpdateVisitService with partial update"
```

---

## Task 8: DeleteVisitService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/DeleteVisitService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/DeleteVisitServiceTest.java`

**Step 1: Teste**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/DeleteVisitServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class DeleteVisitServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;

    @InjectMocks
    private DeleteVisitService service;

    @Test
    void should_deactivate_visit_on_delete() {
        Visit visit = Visit.builder().id(1L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(visit));

        service.execute(1L);

        assertThat(visit.isActive()).isFalse();
        assertThat(visit.getDeactivatedAt()).isNotNull();
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L));
        verify(savePort, never()).save(any());
    }
}
```

**Step 2: Implementar**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/DeleteVisitService.java
package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;

    public void execute(Long id) {
        log.info("Removendo visita (soft delete): id={}", id);

        Visit visit = findPort.findById(id)
                .orElseThrow(() -> new VisitNotFoundException(id));

        visit.deactivate();
        savePort.save(visit);

        log.info("Visita desativada: id={}", id);
    }
}
```

**Step 3: Rodar, verificar PASS, commitar**

```bash
./mvnw test -Dtest=DeleteVisitServiceTest -q
git add src/main/java/com/safralogic/backend/modules/visit/application/service/DeleteVisitService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/DeleteVisitServiceTest.java
git commit -m "feat(visit): add DeleteVisitService with soft delete"
```

---

## Task 9: UploadVisitPhotoService

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoService.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoServiceTest.java`

**Step 1: Teste**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoServiceTest.java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.config.minio.MinioProperties;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

@ExtendWith(MockitoExtension.class)
class UploadVisitPhotoServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;
    @Mock private MinioStorageService minioStorageService;
    @Mock private MinioProperties minioProperties;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private UploadVisitPhotoService service;

    @Test
    void should_upload_photo_and_append_url_to_fotos() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", new byte[]{1, 2, 3});

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(minioStorageService.upload(file)).thenReturn("uuid-foto.jpg");
        when(minioProperties.url()).thenReturn("http://minio:9000");
        when(minioProperties.bucketName()).thenReturn("safralogic");
        when(objectMapper.readValue(eq("[]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(new java.util.ArrayList<>());
        when(objectMapper.writeValueAsString(any())).thenReturn("[\"http://minio:9000/safralogic/uuid-foto.jpg\"]");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(1L, file);

        assertThat(result.getFotos()).contains("uuid-foto.jpg");
        verify(minioStorageService).upload(file);
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        MultipartFile file = new MockMultipartFile("foto", new byte[]{});
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L, file));
    }
}
```

**Step 2: Implementar**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoService.java
package com.safralogic.backend.modules.visit.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.config.minio.MinioProperties;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UploadVisitPhotoService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final MinioStorageService minioStorageService;
    private final MinioProperties minioProperties;
    private final ObjectMapper objectMapper;

    public Visit execute(Long visitId, MultipartFile file) {
        log.info("Upload de foto para visita: visitId={}", visitId);

        Visit visit = findPort.findById(visitId)
                .orElseThrow(() -> new VisitNotFoundException(visitId));

        String fileName = minioStorageService.upload(file);
        String url = minioProperties.url() + "/" + minioProperties.bucketName() + "/" + fileName;

        try {
            String fotosJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> fotos = objectMapper.readValue(fotosJson, new TypeReference<List<String>>() {});
            fotos.add(url);
            visit.setFotos(objectMapper.writeValueAsString(fotos));
        } catch (Exception e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED,
                    "Erro ao atualizar lista de fotos da visita", e);
        }

        Visit saved = savePort.save(visit);
        log.info("Foto adicionada à visita: visitId={}, url={}", visitId, url);
        return saved;
    }
}
```

**Step 3: Rodar, verificar PASS, commitar**

```bash
./mvnw test -Dtest=UploadVisitPhotoServiceTest -q
git add src/main/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoService.java \
        src/test/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoServiceTest.java
git commit -m "feat(visit): add UploadVisitPhotoService"
```

---

## Task 10: VisitModuleFacade

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacade.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacadeImpl.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacadeImplTest.java`

**Step 1: Criar interface**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacade.java
package com.safralogic.backend.modules.visit.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitModuleFacade {
    Visit createVisit(CreateVisitDomainRequest request);
    Visit finalizeVisit(FinalizeVisitDomainRequest request);
    Visit findById(Long id);
    Page<Visit> listByField(Long fieldId, Pageable pageable);
    Visit updateVisit(UpdateVisitDomainRequest request, String usuarioId);
    void deleteVisit(Long id);
    Visit uploadPhoto(Long visitId, MultipartFile file);
}
```

**Step 2: Criar implementação**

```java
// src/main/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacadeImpl.java
package com.safralogic.backend.modules.visit.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.visit.application.service.*;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitModuleFacadeImpl implements VisitModuleFacade {

    private final CreateVisitService createVisitService;
    private final FinalizeVisitService finalizeVisitService;
    private final FindVisitService findVisitService;
    private final ListVisitsService listVisitsService;
    private final UpdateVisitService updateVisitService;
    private final DeleteVisitService deleteVisitService;
    private final UploadVisitPhotoService uploadVisitPhotoService;

    @Override
    public Visit createVisit(CreateVisitDomainRequest request) {
        log.info("Facade: criando visita. fieldId={}", request.fieldId());
        return createVisitService.execute(request);
    }

    @Override
    public Visit finalizeVisit(FinalizeVisitDomainRequest request) {
        log.info("Facade: finalizando visita. id={}", request.visitId());
        return finalizeVisitService.execute(request);
    }

    @Override
    public Visit findById(Long id) {
        log.debug("Facade: buscando visita. id={}", id);
        return findVisitService.execute(id);
    }

    @Override
    public Page<Visit> listByField(Long fieldId, Pageable pageable) {
        log.debug("Facade: listando visitas. fieldId={}", fieldId);
        return listVisitsService.execute(fieldId, pageable);
    }

    @Override
    public Visit updateVisit(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Facade: atualizando visita. id={}", request.id());
        return updateVisitService.execute(request, usuarioId);
    }

    @Override
    public void deleteVisit(Long id) {
        log.info("Facade: removendo visita. id={}", id);
        deleteVisitService.execute(id);
    }

    @Override
    public Visit uploadPhoto(Long visitId, MultipartFile file) {
        log.info("Facade: upload de foto. visitId={}", visitId);
        return uploadVisitPhotoService.execute(visitId, file);
    }
}
```

**Step 3: Teste da facade**

```java
// src/test/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacadeImplTest.java
package com.safralogic.backend.modules.visit.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.service.*;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import java.time.LocalDate;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class VisitModuleFacadeImplTest {

    @Mock private CreateVisitService createVisitService;
    @Mock private FinalizeVisitService finalizeVisitService;
    @Mock private FindVisitService findVisitService;
    @Mock private ListVisitsService listVisitsService;
    @Mock private UpdateVisitService updateVisitService;
    @Mock private DeleteVisitService deleteVisitService;
    @Mock private UploadVisitPhotoService uploadVisitPhotoService;

    @InjectMocks
    private VisitModuleFacadeImpl facade;

    @Test
    void should_delegate_createVisit_to_service() {
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, "user-id", "Visita", LocalDate.now(), null, null, List.of(), null);
        Visit visit = Visit.builder().id(1L).build();
        when(createVisitService.execute(request)).thenReturn(visit);

        Visit result = facade.createVisit(request);

        assertThat(result.getId()).isEqualTo(1L);
        verify(createVisitService).execute(request);
    }

    @Test
    void should_delegate_deleteVisit_to_service() {
        facade.deleteVisit(1L);
        verify(deleteVisitService).execute(1L);
    }
}
```

**Step 4: Rodar, verificar PASS, commitar**

```bash
./mvnw test -Dtest=VisitModuleFacadeImplTest -q
git add src/main/java/com/safralogic/backend/modules/visit/application/facade/ \
        src/test/java/com/safralogic/backend/modules/visit/application/facade/
git commit -m "feat(visit): add VisitModuleFacade"
```

---

## Task 11: Infrastructure — JPA Entity, Repository, Mappers, Adapters

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/entity/VisitJpaEntity.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/VisitRepository.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/mapper/VisitPersistenceMapper.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/adapter/VisitPersistenceAdapter.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/adapter/VisitQueryAdapter.java`

**Step 1: Criar VisitJpaEntity**

```java
// src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/entity/VisitJpaEntity.java
package com.safralogic.backend.modules.visit.infrastructure.repository.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.*;

@Entity
@Table(name = "visits", indexes = {
        @Index(name = "idx_visits_field_id_active", columnList = "field_id, active"),
        @Index(name = "idx_visits_cycle_id", columnList = "cycle_id")
})
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "field_id", nullable = false)
    private FieldJpaEntity field;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cycle_id", nullable = false)
    private CycleJpaEntity cycle;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim")
    private LocalTime horaFim;

    @Column(name = "diagnostico", columnDefinition = "TEXT")
    private String diagnostico;

    @Column(name = "atividades", columnDefinition = "TEXT")
    private String atividades;

    @Column(name = "diagnosticos", columnDefinition = "TEXT")
    private String diagnosticos;

    @Column(name = "proximas_etapas", columnDefinition = "TEXT")
    private String proximasEtapas;

    @Column(name = "fotos", columnDefinition = "TEXT")
    private String fotos;

    @Column(name = "usuario_id", nullable = false)
    private String usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VisitStatus status;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
```

**Step 2: Criar VisitRepository**

```java
// src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/VisitRepository.java
package com.safralogic.backend.modules.visit.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

@Repository
public interface VisitRepository extends JpaRepository<VisitJpaEntity, Long> {

    @Query("SELECT v FROM VisitJpaEntity v WHERE v.field.id = :fieldId ORDER BY v.date DESC, v.horaInicio DESC")
    Page<VisitJpaEntity> findAllByFieldId(@Param("fieldId") Long fieldId, Pageable pageable);
}
```

**Step 3: Criar VisitPersistenceMapper**

```java
// src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/mapper/VisitPersistenceMapper.java
package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

@Mapper(componentModel = "spring")
public interface VisitPersistenceMapper {

    @Mapping(target = "field", source = "fieldId")
    @Mapping(target = "cycle", source = "cycleId")
    VisitJpaEntity toJpaEntity(Visit visit);

    @Mapping(target = "fieldId", source = "jpaEntity.field.id")
    @Mapping(target = "cycleId", source = "jpaEntity.cycle.id")
    Visit toDomainEntity(VisitJpaEntity jpaEntity);

    default FieldJpaEntity mapFieldId(Long fieldId) {
        if (fieldId == null) return null;
        return FieldJpaEntity.builder().id(fieldId).build();
    }

    default CycleJpaEntity mapCycleId(Long cycleId) {
        if (cycleId == null) return null;
        return CycleJpaEntity.builder().id(cycleId).build();
    }
}
```

**Step 4: Criar VisitPersistenceAdapter**

```java
// src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/adapter/VisitPersistenceAdapter.java
package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitPersistenceAdapter implements VisitSavePort {

    private final VisitRepository repository;
    private final VisitPersistenceMapper mapper;

    @Override
    @Transactional
    public Visit save(Visit visit) {
        log.debug("Persistindo visita: fieldId={}", visit.getFieldId());
        try {
            VisitJpaEntity entity = mapper.toJpaEntity(visit);
            VisitJpaEntity saved = repository.save(entity);
            return mapper.toDomainEntity(saved);
        } catch (Exception e) {
            log.error("Erro ao salvar visita: {}", e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_CREATE_FAILED,
                    "Erro ao salvar visita", e);
        }
    }
}
```

**Step 5: Criar VisitQueryAdapter**

```java
// src/main/java/com/safralogic/backend/modules/visit/infrastructure/repository/adapter/VisitQueryAdapter.java
package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitQueryAdapter implements VisitFindPort, VisitListPort {

    private final VisitRepository repository;
    private final VisitPersistenceMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<Visit> findById(Long id) {
        try {
            log.debug("Buscando visita por id: id={}", id);
            return repository.findById(id).map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar visita: id={}, erro={}", id, e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao buscar visita por ID", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Visit> findAllByFieldId(Long fieldId, Pageable pageable) {
        try {
            log.debug("Listando visitas do talhao: fieldId={}", fieldId);
            return repository.findAllByFieldId(fieldId, pageable)
                    .map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao listar visitas: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao listar visitas do talhão", e);
        }
    }
}
```

**Step 6: Compilar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS. Se houver erro de MapStruct (mapeamento ambíguo), verificar se os métodos `mapFieldId` e `mapCycleId` têm assinaturas distintas.

**Step 7: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/infrastructure/
git commit -m "feat(visit): add infrastructure layer — JPA entity, repository, mappers, adapters"
```

---

## Task 12: API Layer — DTOs, Mapper e Controller

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/dto/request/CreateVisitRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/dto/request/UpdateVisitRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/dto/request/DiagnosticoItemRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/dto/response/VisitResponse.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/dto/response/DiagnosticoItemResponse.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/mapper/VisitApiMapper.java`
- Create: `src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java`
- Create: `src/test/java/com/safralogic/backend/modules/visit/api/controller/VisitControllerTest.java`

**Step 1: Criar DTOs de request**

```java
// src/main/java/com/safralogic/backend/modules/visit/api/dto/request/DiagnosticoItemRequest.java
package com.safralogic.backend.modules.visit.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Item de diagnóstico vinculado ao catálogo AgriLibrary")
public record DiagnosticoItemRequest(

        @NotNull
        @Schema(description = "ID do item no catálogo AgriLibrary", example = "42")
        Long agrilibraryId,

        @NotBlank
        @Schema(description = "Nível de incidência", example = "ALTO", allowableValues = {"BAIXO", "MEDIO", "ALTO"})
        String nivel
) {}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/api/dto/request/CreateVisitRequest.java
package com.safralogic.backend.modules.visit.api.dto.request;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Dados para criação de uma visita técnica")
public record CreateVisitRequest(

        @NotBlank
        @Schema(description = "Título da visita", example = "Monitoramento de Pragas - V4")
        String title,

        @NotNull
        @Schema(description = "Data da visita", example = "2026-03-19")
        LocalDate date,

        @Schema(description = "Diagnóstico geral da situação")
        String diagnostico,

        @Schema(description = "Atividades realizadas na visita")
        String atividades,

        @Schema(description = "Lista de diagnósticos de pragas/doenças/deficiências")
        List<DiagnosticoItemRequest> diagnosticos,

        @Schema(description = "Recomendações técnicas e próximas etapas")
        String proximasEtapas
) {}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/api/dto/request/UpdateVisitRequest.java
package com.safralogic.backend.modules.visit.api.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para atualização de uma visita técnica (partial update)")
public record UpdateVisitRequest(

        @Schema(description = "Novo título da visita")
        String title,

        @Schema(description = "Diagnóstico geral atualizado")
        String diagnostico,

        @Schema(description = "Atividades realizadas")
        String atividades,

        @Schema(description = "Lista atualizada de diagnósticos")
        List<DiagnosticoItemRequest> diagnosticos,

        @Schema(description = "Recomendações técnicas atualizadas")
        String proximasEtapas
) {}
```

**Step 2: Criar DTOs de response**

```java
// src/main/java/com/safralogic/backend/modules/visit/api/dto/response/DiagnosticoItemResponse.java
package com.safralogic.backend.modules.visit.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Item de diagnóstico com dados desnormalizados do catálogo")
public record DiagnosticoItemResponse(

        @Schema(description = "ID do item no catálogo AgriLibrary", example = "42")
        Long agrilibraryId,

        @Schema(description = "Nome do item", example = "Lagarta-do-cartucho")
        String nome,

        @Schema(description = "Tipo do item", example = "PEST")
        String tipo,

        @Schema(description = "Nível de incidência", example = "ALTO")
        String nivel
) {}
```

```java
// src/main/java/com/safralogic/backend/modules/visit/api/dto/response/VisitResponse.java
package com.safralogic.backend.modules.visit.api.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados de uma visita técnica")
public record VisitResponse(

        @Schema(description = "ID da visita", example = "1") Long id,
        @Schema(description = "ID do talhão", example = "5") Long fieldId,
        @Schema(description = "ID do ciclo", example = "10") Long cycleId,
        @Schema(description = "Título da visita") String title,
        @Schema(description = "Data da visita") LocalDate date,
        @Schema(description = "Hora de início (automático)") LocalTime horaInicio,
        @Schema(description = "Hora de término (null enquanto OPEN)", nullable = true) LocalTime horaFim,
        @Schema(description = "Diagnóstico geral") String diagnostico,
        @Schema(description = "Atividades realizadas") String atividades,
        @Schema(description = "Diagnósticos de pragas/doenças/deficiências") List<DiagnosticoItemResponse> diagnosticos,
        @Schema(description = "Próximas etapas recomendadas") String proximasEtapas,
        @Schema(description = "URLs das fotos armazenadas no MinIO") List<String> fotos,
        @Schema(description = "UUID do agrônomo responsável") String usuarioId,
        @Schema(description = "Status da visita") VisitStatus status,
        @Schema(description = "Data de criação") LocalDateTime createdAt,
        @Schema(description = "Data de atualização") LocalDateTime updatedAt
) {}
```

**Step 3: Criar VisitApiMapper**

> ATENÇÃO: `diagnosticos` e `fotos` são `String` JSON no domínio, mas `List<?>` na response. O mapper precisa de métodos de conversão via Jackson. Use `@Named` + `@Mapping` com qualifiedByName.

```java
// src/main/java/com/safralogic/backend/modules/visit/api/mapper/VisitApiMapper.java
package com.safralogic.backend.modules.visit.api.mapper;

import java.util.Collections;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticoItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

@Mapper(componentModel = "spring")
public abstract class VisitApiMapper {

    @Autowired
    protected ObjectMapper objectMapper;

    @Mapping(target = "diagnosticos", source = "diagnosticos", qualifiedByName = "jsonToDiagnosticoList")
    @Mapping(target = "fotos", source = "fotos", qualifiedByName = "jsonToFotoList")
    public abstract VisitResponse toResponse(Visit visit);

    @Named("jsonToDiagnosticoList")
    protected List<DiagnosticoItemResponse> jsonToDiagnosticoList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            List<DiagnosticoItem> items = objectMapper.readValue(json, new TypeReference<List<DiagnosticoItem>>() {});
            return items.stream()
                    .map(i -> new DiagnosticoItemResponse(i.agrilibraryId(), i.nome(), i.tipo(), i.nivel()))
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @Named("jsonToFotoList")
    protected List<String> jsonToFotoList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
```

**Step 4: Criar VisitController**

```java
// src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java
package com.safralogic.backend.modules.visit.api.controller;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.visit.api.dto.request.CreateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.request.UpdateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Visits", description = "Endpoints para gerenciamento de Visitas Técnicas nos talhões")
public class VisitController {

    private final VisitModuleFacade facade;
    private final VisitApiMapper mapper;

    @PostMapping("/fields/{fieldId}/visits")
    @Operation(summary = "Criar visita", description = "Cria uma nova visita técnica. horaInicio é registrado automaticamente. Requer ciclo ativo no talhão.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Visita criada", content = @Content(schema = @Schema(implementation = VisitResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Talhão sem ciclo ativo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<VisitResponse> createVisit(
            @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
            @RequestBody @Valid CreateVisitRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String userId = jwt.getSubject();
        log.info("Criando visita: fieldId={}, userId={}", fieldId, userId);

        List<DiagnosticoItem> diagnosticos = request.diagnosticos() == null ? Collections.emptyList() :
                request.diagnosticos().stream()
                        .map(d -> new DiagnosticoItem(d.agrilibraryId(), null, null, d.nivel()))
                        .toList();

        CreateVisitDomainRequest domainRequest = new CreateVisitDomainRequest(
                fieldId, userId, request.title(), request.date(),
                request.diagnostico(), request.atividades(), diagnosticos, request.proximasEtapas());

        Visit saved = facade.createVisit(domainRequest);
        log.info("Visita criada: id={}", saved.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(saved));
    }

    @GetMapping("/fields/{fieldId}/visits")
    @Operation(summary = "Listar visitas", description = "Lista paginada de visitas técnicas do talhão, ordenada por data e hora decrescente.")
    @ApiResponse(responseCode = "200", description = "Lista retornada")
    public ResponseEntity<Page<VisitResponse>> listVisitsByField(
            @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
            @Parameter(hidden = true) Pageable pageable) {

        log.debug("Listando visitas: fieldId={}", fieldId);
        Page<VisitResponse> response = facade.listByField(fieldId, pageable).map(mapper::toResponse);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/visits/{id}")
    @Operation(summary = "Buscar visita", description = "Retorna os detalhes de uma visita técnica pelo ID.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visita encontrada"),
            @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<VisitResponse> findById(
            @Parameter(description = "ID da visita", required = true) @PathVariable Long id) {

        log.debug("Buscando visita: id={}", id);
        return ResponseEntity.ok(mapper.toResponse(facade.findById(id)));
    }

    @PutMapping("/visits/{id}/finalize")
    @Operation(summary = "Finalizar visita", description = "Encerra a visita técnica. horaFim é registrado automaticamente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visita finalizada"),
            @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Visita já finalizada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<VisitResponse> finalizeVisit(
            @Parameter(description = "ID da visita", required = true) @PathVariable Long id) {

        log.info("Finalizando visita: id={}", id);
        Visit finalized = facade.finalizeVisit(new FinalizeVisitDomainRequest(id));
        log.info("Visita finalizada: id={}, horaFim={}", id, finalized.getHoraFim());
        return ResponseEntity.ok(mapper.toResponse(finalized));
    }

    @PutMapping("/visits/{id}")
    @Operation(summary = "Atualizar visita", description = "Edita os dados de uma visita (partial update — apenas campos enviados são alterados).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visita atualizada"),
            @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<VisitResponse> updateVisit(
            @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
            @RequestBody UpdateVisitRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String userId = jwt.getSubject();
        log.info("Atualizando visita: id={}, userId={}", id, userId);

        List<DiagnosticoItem> diagnosticos = request.diagnosticos() == null ? null :
                request.diagnosticos().stream()
                        .map(d -> new DiagnosticoItem(d.agrilibraryId(), null, null, d.nivel()))
                        .toList();

        UpdateVisitDomainRequest domainRequest = new UpdateVisitDomainRequest(
                id, request.title(), request.diagnostico(),
                request.atividades(), diagnosticos, request.proximasEtapas());

        return ResponseEntity.ok(mapper.toResponse(facade.updateVisit(domainRequest, userId)));
    }

    @DeleteMapping("/visits/{id}")
    @Operation(summary = "Excluir visita", description = "Realiza exclusão lógica (soft delete) da visita técnica.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Visita excluída"),
            @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Void> deleteVisit(
            @Parameter(description = "ID da visita", required = true) @PathVariable Long id) {

        log.info("Excluindo visita: id={}", id);
        facade.deleteVisit(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/visits/{id}/photos")
    @Operation(summary = "Upload de foto", description = "Faz upload de uma foto para a visita no MinIO. A URL é armazenada na visita.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Foto adicionada"),
            @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<VisitResponse> uploadPhoto(
            @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {

        log.info("Upload de foto: visitId={}, fileName={}", id, file.getOriginalFilename());
        Visit updated = facade.uploadPhoto(id, file);
        return ResponseEntity.ok(mapper.toResponse(updated));
    }
}
```

**Step 5: Escrever teste do controller (RED)**

```java
// src/test/java/com/safralogic/backend/modules/visit/api/controller/VisitControllerTest.java
package com.safralogic.backend.modules.visit.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import com.safralogic.backend.modules.visit.api.dto.request.CreateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

@ExtendWith(MockitoExtension.class)
class VisitControllerTest {

    @Mock private VisitModuleFacade facade;
    @Mock private VisitApiMapper mapper;
    @Mock private Jwt jwt;

    @InjectMocks
    private VisitController controller;

    @Test
    void should_createVisit_andReturn201() {
        CreateVisitRequest request = new CreateVisitRequest("Monitoramento", LocalDate.now(), null, null, List.of(), null);
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        VisitResponse response = new VisitResponse(1L, 5L, 10L, "Monitoramento", LocalDate.now(),
                LocalTime.now(), null, null, null, List.of(), null, List.of(), "user-id",
                VisitStatus.OPEN, null, null);

        when(jwt.getSubject()).thenReturn("user-id");
        when(facade.createVisit(any())).thenReturn(visit);
        when(mapper.toResponse(visit)).thenReturn(response);

        ResponseEntity<VisitResponse> result = controller.createVisit(5L, request, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().status()).isEqualTo(VisitStatus.OPEN);
    }

    @Test
    void should_finalizeVisit_andReturn200() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.FINALIZED).horaFim(LocalTime.now()).build();
        VisitResponse response = new VisitResponse(1L, 5L, 10L, "Monitoramento", LocalDate.now(),
                LocalTime.now(), LocalTime.now(), null, null, List.of(), null, List.of(), "user-id",
                VisitStatus.FINALIZED, null, null);

        when(facade.finalizeVisit(any())).thenReturn(visit);
        when(mapper.toResponse(visit)).thenReturn(response);

        ResponseEntity<VisitResponse> result = controller.finalizeVisit(1L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().status()).isEqualTo(VisitStatus.FINALIZED);
    }

    @Test
    void should_deleteVisit_andReturn204() {
        ResponseEntity<Void> result = controller.deleteVisit(1L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }
}
```

**Step 6: Rodar todos os testes**

```bash
./mvnw test -Dtest=VisitControllerTest -q
```
Expected: BUILD SUCCESS, 3 tests passing.

**Step 7: Compilar tudo**

```bash
./mvnw compile -q
```

**Step 8: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/ \
        src/test/java/com/safralogic/backend/modules/visit/api/
git commit -m "feat(visit): add API layer — DTOs, mapper and controller"
```

---

## Task 13: messages.properties e teste de compilação final

**Files:**
- Modify: `src/main/resources/messages.properties`

**Step 1: Adicionar entradas ao final do arquivo**

```properties
# ===== ERROS DE VISIT (VisitErrorCode) =====

# Visita não encontrada (404)
visit.not-found=Visita técnica não encontrada
visit.not-found.detail=Nenhuma visita foi encontrada com o identificador informado.

# Sem ciclo ativo (422)
visit.no-active-cycle=Nenhum ciclo ativo para este talhão
visit.no-active-cycle.detail=Só é possível registrar uma visita em talhões com ciclo ativo.

# Visita já finalizada (409)
visit.already-finalized=Visita técnica já foi finalizada
visit.already-finalized.detail=Não é possível finalizar uma visita que já possui status FINALIZED.

# Item do catálogo não encontrado (404)
visit.agrilibrary-item-not-found=Item do catálogo não encontrado
visit.agrilibrary-item-not-found.detail=Um ou mais itens de diagnóstico informados não foram encontrados na biblioteca agrícola.

# Erro ao criar (500)
visit.create-failed=Erro ao criar visita técnica
visit.create-failed.detail=Ocorreu um erro ao salvar a visita técnica.

# Erro ao ler (500)
visit.read-failed=Erro ao consultar visita técnica
visit.read-failed.detail=Ocorreu uma falha técnica ao buscar os dados da visita.

# Erro ao atualizar (500)
visit.update-failed=Erro ao atualizar visita técnica
visit.update-failed.detail=Não foi possível atualizar os dados da visita técnica.

# Erro no upload de foto (500)
visit.photo-upload-failed=Erro ao fazer upload da foto
visit.photo-upload-failed.detail=Não foi possível salvar a foto no servidor de armazenamento.
```

**Step 2: Rodar TODOS os testes do módulo visit**

```bash
./mvnw test -Dtest="com.safralogic.backend.modules.visit.**" -q
```
Expected: BUILD SUCCESS, todos os testes passando.

**Step 3: Compilação final completa**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS sem erros.

**Step 4: Commit final**

```bash
git add src/main/resources/messages.properties
git commit -m "feat(visit): add i18n messages for visit module"
```

---

## Checklist final antes de declarar completo

- [ ] Nenhuma classe de domínio importa Spring, JPA ou framework externo
- [ ] Toda injeção é por construtor (`@RequiredArgsConstructor`)
- [ ] Nenhum import não utilizado
- [ ] Controller só chama facade, facade delega para services, services usam ports
- [ ] `diagnosticos` e `fotos` são JSON strings no domínio, List<?> na response (conversão no mapper)
- [ ] `horaInicio` setado automaticamente no CreateVisitService
- [ ] `horaFim` setado automaticamente no FinalizeVisitService via `visit.finish()`
- [ ] `cycleId` resolvido automaticamente via CycleFindPort no CreateVisitService
- [ ] Soft delete via `visit.deactivate()` + `@SQLRestriction("active = true")`
- [ ] Todos os services têm testes RED → GREEN
- [ ] `./mvnw compile -q` passa sem erros
