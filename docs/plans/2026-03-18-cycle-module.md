# Cycle Module Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Implementar o módulo de Ciclos de Cultura (Safras) para agrupar operações e análises de um talhão no tempo, com CRUD completo e regras de negócio de ciclo único ativo por talhão.

**Architecture:** Hexagonal pura seguindo o padrão do módulo `field`. Domínio sem dependência de framework. Services orquestram via ports (interfaces). Adapters implementam os ports usando JPA + MapStruct.

**Tech Stack:** Java 21, Spring Boot 3.4.3, Spring Data JPA, MapStruct, Lombok, JUnit 5 + Mockito, Maven.

---

## Contexto do Projeto

- Package base: `com.safralogic.backend.modules.cycle`
- Diretórios já criados (vazios): `src/main/java/.../modules/cycle/` e `src/test/java/.../modules/cycle/`
- `messages.properties` já tem todas as entradas do ciclo **menos** `cycle.field-has-no-crop`
- Rodar testes: `./mvnw test -Dtest=<NomeDaClasse> -Dsurefire.failIfNoSpecifiedTests=false`
- Rodar todos os testes: `./mvnw test`
- `CycleStatus` no banco: `@Enumerated(EnumType.STRING)` → armazenado como VARCHAR ("ACTIVE"/"COMPLETED")

---

## Task 1: Domain — Enum CycleStatus e CycleErrorCode

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/enums/CycleStatus.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/enums/CycleErrorCode.java`

**Step 1: Criar CycleStatus**

```java
package com.safralogic.backend.modules.cycle.domain.enums;

public enum CycleStatus {
    ACTIVE,
    COMPLETED
}
```

**Step 2: Criar CycleErrorCode**

```java
package com.safralogic.backend.modules.cycle.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CycleErrorCode {

    CYCLE_NOT_FOUND("cycle.not-found"),
    CYCLE_ACTIVE_ALREADY_EXISTS("cycle.active-already-exists"),
    CYCLE_ALREADY_COMPLETED("cycle.already-completed"),
    CYCLE_INVALID_DATE("cycle.invalid-date"),
    CYCLE_PERSISTENCE_ERROR("cycle.persistence-error"),
    CYCLE_FIELD_HAS_NO_CROP("cycle.field-has-no-crop");

    private final String messageKey;
}
```

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/domain/enums/
git commit -m "feat(cycle): add CycleStatus and CycleErrorCode enums"
```

---

## Task 2: Domain — Entidade Cycle e DTOs

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/entity/Cycle.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/dto/CreateCycleDomainRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/dto/UpdateCycleDomainRequest.java`

**Step 1: Criar Cycle (POJO puro — sem Spring, sem JPA)**

```java
package com.safralogic.backend.modules.cycle.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Cycle {

    private Long id;
    private Long fieldId;
    private String name;
    private String culture;
    private LocalDate startDate;
    private LocalDate endDate;

    @Builder.Default
    private CycleStatus status = CycleStatus.ACTIVE;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

**Step 2: Criar CreateCycleDomainRequest**

```java
package com.safralogic.backend.modules.cycle.domain.dto;

import java.time.LocalDate;

public record CreateCycleDomainRequest(
        Long fieldId,
        String name,
        LocalDate startDate
) {}
```

**Step 3: Criar UpdateCycleDomainRequest**

```java
package com.safralogic.backend.modules.cycle.domain.dto;

import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

public record UpdateCycleDomainRequest(
        Long cycleId,
        String name,
        LocalDate startDate,
        CycleStatus status
) {}
```

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/domain/
git commit -m "feat(cycle): add Cycle domain entity and DTOs"
```

---

## Task 3: Domain — Ports (interfaces de saída)

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/port/CycleSavePort.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/port/CycleFindPort.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/port/CycleListPort.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/domain/port/CycleDeletePort.java`

**Step 1: CycleSavePort**

```java
package com.safralogic.backend.modules.cycle.domain.port;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleSavePort {
    Cycle save(Cycle cycle);
}
```

**Step 2: CycleFindPort**

```java
package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleFindPort {
    Optional<Cycle> findById(Long id);
    Optional<Cycle> findActiveByFieldId(Long fieldId);
}
```

**Step 3: CycleListPort**

```java
package com.safralogic.backend.modules.cycle.domain.port;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleListPort {
    List<Cycle> findAllByFieldId(Long fieldId);
}
```

**Step 4: CycleDeletePort**

```java
package com.safralogic.backend.modules.cycle.domain.port;

public interface CycleDeletePort {
    void deleteById(Long id);
}
```

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/domain/port/
git commit -m "feat(cycle): add cycle output ports"
```

---

## Task 4: Application — Exceções do módulo

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/exception/CycleNotFoundException.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/exception/CycleBusinessException.java`
- Modify: `src/main/resources/messages.properties`

**Step 1: Adicionar mensagem faltante no messages.properties**

Adicionar no bloco `# ===== ERROS DE CYCLE (CycleErrorCode) =====` (após a última linha existente do bloco cycle):

```properties
cycle.field-has-no-crop=Talhão sem cultura definida
cycle.field-has-no-crop.detail=Não é possível iniciar um ciclo em um talhão que não possui uma cultura atual definida.
```

**Step 2: Criar CycleNotFoundException**

```java
package com.safralogic.backend.modules.cycle.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class CycleNotFoundException extends BusinessException {

    private final Long cycleId;

    public CycleNotFoundException(Long cycleId) {
        super(CycleErrorCode.CYCLE_NOT_FOUND.getMessageKey(),
                "Ciclo não encontrado: id=" + cycleId,
                HttpStatus.NOT_FOUND);
        this.cycleId = cycleId;
        if (cycleId != null) {
            addMetadata("cycleId", cycleId);
        }
    }
}
```

**Step 3: Criar CycleBusinessException**

```java
package com.safralogic.backend.modules.cycle.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class CycleBusinessException extends BusinessException {

    private final CycleErrorCode cycleErrorCode;

    private static HttpStatus resolveStatus(CycleErrorCode errorCode) {
        return switch (errorCode) {
            case CYCLE_PERSISTENCE_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            case CYCLE_ACTIVE_ALREADY_EXISTS, CYCLE_ALREADY_COMPLETED -> HttpStatus.CONFLICT;
            case CYCLE_INVALID_DATE -> HttpStatus.BAD_REQUEST;
            case CYCLE_FIELD_HAS_NO_CROP -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    public CycleBusinessException(CycleErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.cycleErrorCode = errorCode;
    }

    public CycleBusinessException(CycleErrorCode errorCode, String message, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.cycleErrorCode = errorCode;
    }
}
```

**Step 4: Verificar que BusinessException tem `addMetadata` — confirmar no código existente antes de prosseguir**

Ler: `src/main/java/com/safralogic/backend/shared/exception/BusinessException.java` para confirmar a assinatura de `addMetadata`.

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/application/exception/
git add src/main/resources/messages.properties
git commit -m "feat(cycle): add cycle exceptions and missing message key"
```

---

## Task 5: Infrastructure — JPA Entity, Repository e Mappers

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/infrastructure/repository/entity/CycleJpaEntity.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/infrastructure/repository/CycleRepository.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/infrastructure/repository/mapper/CyclePersistenceMapper.java`

**Step 1: Criar CycleJpaEntity**

```java
package com.safralogic.backend.modules.cycle.infrastructure.repository.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

import lombok.*;

@Entity
@Table(name = "cycles", indexes = {
        @Index(name = "idx_cycles_field_id_status", columnList = "field_id, status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CycleJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "field_id", nullable = false)
    private FieldJpaEntity field;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "culture", nullable = false)
    private String culture;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CycleStatus status;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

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

**Step 2: Criar CycleRepository**

```java
package com.safralogic.backend.modules.cycle.infrastructure.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;

@Repository
public interface CycleRepository extends JpaRepository<CycleJpaEntity, Long> {

    @Query("SELECT c FROM CycleJpaEntity c WHERE c.field.id = :fieldId AND c.status = :status")
    Optional<CycleJpaEntity> findByFieldIdAndStatus(
            @Param("fieldId") Long fieldId,
            @Param("status") CycleStatus status);

    @Query("SELECT c FROM CycleJpaEntity c WHERE c.field.id = :fieldId ORDER BY c.startDate DESC")
    List<CycleJpaEntity> findAllByFieldId(@Param("fieldId") Long fieldId);
}
```

**Step 3: Criar CyclePersistenceMapper**

```java
package com.safralogic.backend.modules.cycle.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

@Mapper(componentModel = "spring")
public interface CyclePersistenceMapper {

    @Mapping(target = "field", source = "fieldId")
    CycleJpaEntity toJpaEntity(Cycle cycle);

    @Mapping(target = "fieldId", source = "jpaEntity.field.id")
    Cycle toDomainEntity(CycleJpaEntity jpaEntity);

    default FieldJpaEntity mapFieldIdToEntity(Long fieldId) {
        if (fieldId == null) return null;
        return FieldJpaEntity.builder().id(fieldId).build();
    }
}
```

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/infrastructure/
git commit -m "feat(cycle): add JPA entity, repository and persistence mapper"
```

---

## Task 6: Infrastructure — Adapters de persistência

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/infrastructure/repository/adapter/CyclePersistenceAdapter.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/infrastructure/repository/adapter/CycleQueryAdapter.java`

**Step 1: Criar CyclePersistenceAdapter**

```java
package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleDeletePort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CyclePersistenceAdapter implements CycleSavePort, CycleDeletePort {

    private final CycleRepository repository;
    private final CyclePersistenceMapper mapper;

    @Override
    @Transactional
    public Cycle save(Cycle cycle) {
        log.debug("Persistindo ciclo: fieldId={}, name={}", cycle.getFieldId(), cycle.getName());
        try {
            CycleJpaEntity entity = mapper.toJpaEntity(cycle);
            CycleJpaEntity saved = repository.save(entity);
            return mapper.toDomainEntity(saved);
        } catch (Exception e) {
            log.error("Erro ao salvar ciclo no banco: erro={}", e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao salvar ciclo", e);
        }
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        log.debug("Deletando ciclo: id={}", id);
        try {
            repository.deleteById(id);
        } catch (Exception e) {
            log.error("Erro ao deletar ciclo no banco: id={}, erro={}", id, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao deletar ciclo", e);
        }
    }
}
```

**Step 2: Criar CycleQueryAdapter**

```java
package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CycleQueryAdapter implements CycleFindPort, CycleListPort {

    private final CycleRepository repository;
    private final CyclePersistenceMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<Cycle> findById(Long id) {
        try {
            log.debug("Buscando ciclo por id: id={}", id);
            return repository.findById(id).map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ciclo: id={}, erro={}", id, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao buscar ciclo por ID", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cycle> findActiveByFieldId(Long fieldId) {
        try {
            log.debug("Buscando ciclo ativo do talhao: fieldId={}", fieldId);
            return repository.findByFieldIdAndStatus(fieldId, CycleStatus.ACTIVE)
                    .map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ciclo ativo: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao buscar ciclo ativo do talhão", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cycle> findAllByFieldId(Long fieldId) {
        try {
            log.debug("Listando ciclos do talhao: fieldId={}", fieldId);
            return repository.findAllByFieldId(fieldId).stream()
                    .map(mapper::toDomainEntity)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar ciclos do talhao: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao listar ciclos do talhão", e);
        }
    }
}
```

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/infrastructure/repository/adapter/
git commit -m "feat(cycle): add persistence and query adapters"
```

---

## Task 7: Application — Services (com TDD)

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/service/CreateCycleService.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/service/FindCycleService.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/service/ListCyclesService.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/service/UpdateCycleService.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/service/DeleteCycleService.java`
- Create (tests): `src/test/java/com/safralogic/backend/modules/cycle/application/service/CreateCycleServiceTest.java`
- Create (tests): `src/test/java/com/safralogic/backend/modules/cycle/application/service/FindCycleServiceTest.java`
- Create (tests): `src/test/java/com/safralogic/backend/modules/cycle/application/service/ListCyclesServiceTest.java`
- Create (tests): `src/test/java/com/safralogic/backend/modules/cycle/application/service/UpdateCycleServiceTest.java`
- Create (tests): `src/test/java/com/safralogic/backend/modules/cycle/application/service/DeleteCycleServiceTest.java`

---

### Task 7a: CreateCycleService (TDD)

**Step 1: Escrever o teste primeiro**

```java
package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;

@ExtendWith(MockitoExtension.class)
class CreateCycleServiceTest {

    @Mock private CycleSavePort savePort;
    @Mock private CycleFindPort findPort;
    @Mock private FieldFindPort fieldFindPort;

    @InjectMocks
    private CreateCycleService service;

    @Test
    void should_createCycle_when_fieldHasCropAndNoActiveCycle() {
        // Arrange
        Field field = Field.builder().id(1L).currentCrop("Soja").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, "Safra Soja 2025/26", LocalDate.of(2025, 10, 1));

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());

        Cycle saved = Cycle.builder().id(10L).fieldId(1L).name("Safra Soja 2025/26")
                .culture("Soja").status(CycleStatus.ACTIVE).build();
        when(savePort.save(any(Cycle.class))).thenReturn(saved);

        // Act
        Cycle result = service.execute(request);

        // Assert
        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getCulture()).isEqualTo("Soja");
        assertThat(result.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        verify(savePort).save(any(Cycle.class));
    }

    @Test
    void should_throw_when_fieldNotFound() {
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(99L, "Safra", LocalDate.now());
        when(fieldFindPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_fieldHasNoCrop() {
        Field field = Field.builder().id(1L).currentCrop(null).build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, "Safra", LocalDate.now());
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_activeAlreadyExists() {
        Field field = Field.builder().id(1L).currentCrop("Milho").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, "Safra", LocalDate.now());
        Cycle existing = Cycle.builder().id(5L).status(CycleStatus.ACTIVE).build();

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.of(existing));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }
}
```

**Step 2: Rodar o teste — confirmar que falha por ClassNotFoundException**

```bash
./mvnw test -Dtest=CreateCycleServiceTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: FAIL (CreateCycleService não existe ainda)

**Step 3: Implementar CreateCycleService**

```java
package com.safralogic.backend.modules.cycle.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateCycleService {

    private final CycleSavePort savePort;
    private final CycleFindPort findPort;
    private final FieldFindPort fieldFindPort;

    public Cycle execute(CreateCycleDomainRequest request) {
        log.info("Iniciando criacao de ciclo: fieldId={}", request.fieldId());

        Field field = fieldFindPort.findById(request.fieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", request.fieldId()));

        if (field.getCurrentCrop() == null || field.getCurrentCrop().isBlank()) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_FIELD_HAS_NO_CROP,
                    "Talhão sem cultura definida: fieldId=" + request.fieldId());
        }

        findPort.findActiveByFieldId(request.fieldId()).ifPresent(active -> {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_ACTIVE_ALREADY_EXISTS,
                    "Já existe ciclo ativo para o talhão: fieldId=" + request.fieldId());
        });

        Cycle newCycle = Cycle.builder()
                .fieldId(request.fieldId())
                .name(request.name())
                .culture(field.getCurrentCrop())
                .startDate(request.startDate())
                .status(CycleStatus.ACTIVE)
                .build();

        Cycle saved = savePort.save(newCycle);
        log.info("Ciclo criado com sucesso: id={}, fieldId={}", saved.getId(), saved.getFieldId());
        return saved;
    }
}
```

> **Nota:** Verificar se `FieldNotFoundException` existe no projeto. Se não existir, usar `FieldBusinessException` com `FIELD_NOT_FOUND`. Ler `src/main/java/com/safralogic/backend/modules/field/application/exception/FieldNotFoundException.java` antes de escrever.

**Step 4: Rodar testes — confirmar PASS**

```bash
./mvnw test -Dtest=CreateCycleServiceTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: 4 testes passando

---

### Task 7b: FindCycleService (TDD)

**Step 1: Escrever o teste**

```java
package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

@ExtendWith(MockitoExtension.class)
class FindCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @InjectMocks private FindCycleService service;

    @Test
    void should_returnCycle_when_found() {
        Cycle cycle = Cycle.builder().id(1L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(cycle));

        Cycle result = service.execute(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void should_throw_when_notFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        assertThrows(CycleNotFoundException.class, () -> service.execute(99L));
    }
}
```

**Step 2: Implementar FindCycleService**

```java
package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindCycleService {

    private final CycleFindPort findPort;

    public Cycle execute(Long id) {
        log.debug("Buscando ciclo: id={}", id);
        return findPort.findById(id)
                .orElseThrow(() -> new CycleNotFoundException(id));
    }
}
```

**Step 3: Rodar testes**

```bash
./mvnw test -Dtest=FindCycleServiceTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: 2 testes passando

---

### Task 7c: ListCyclesService (TDD)

**Step 1: Escrever o teste**

```java
package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;

@ExtendWith(MockitoExtension.class)
class ListCyclesServiceTest {

    @Mock private CycleListPort listPort;
    @InjectMocks private ListCyclesService service;

    @Test
    void should_returnCycles_for_field() {
        List<Cycle> cycles = List.of(
            Cycle.builder().id(1L).fieldId(5L).build(),
            Cycle.builder().id(2L).fieldId(5L).build()
        );
        when(listPort.findAllByFieldId(5L)).thenReturn(cycles);

        List<Cycle> result = service.execute(5L);

        assertThat(result).hasSize(2);
        verify(listPort).findAllByFieldId(5L);
    }

    @Test
    void should_returnEmptyList_when_noCycles() {
        when(listPort.findAllByFieldId(5L)).thenReturn(List.of());
        assertThat(service.execute(5L)).isEmpty();
    }
}
```

**Step 2: Implementar ListCyclesService**

```java
package com.safralogic.backend.modules.cycle.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListCyclesService {

    private final CycleListPort listPort;

    public List<Cycle> execute(Long fieldId) {
        log.debug("Listando ciclos do talhao: fieldId={}", fieldId);
        return listPort.findAllByFieldId(fieldId);
    }
}
```

**Step 3: Rodar testes**

```bash
./mvnw test -Dtest=ListCyclesServiceTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: 2 testes passando

---

### Task 7d: UpdateCycleService (TDD)

**Step 1: Escrever o teste**

```java
package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;

@ExtendWith(MockitoExtension.class)
class UpdateCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @Mock private CycleSavePort savePort;
    @InjectMocks private UpdateCycleService service;

    @Test
    void should_updateName_when_onlyNameProvided() {
        Cycle existing = Cycle.builder().id(1L).name("Old Name").status(CycleStatus.ACTIVE).build();
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(1L, "New Name", null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getName()).isEqualTo("New Name");
        assertThat(result.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        assertThat(result.getEndDate()).isNull();
    }

    @Test
    void should_complete_and_setEndDate_when_statusCompleted() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).startDate(LocalDate.of(2025, 1, 1)).build();
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(1L, null, null, CycleStatus.COMPLETED);

        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(result.getEndDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void should_throw_when_cycleNotFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(99L, null, null, null);
        assertThrows(CycleNotFoundException.class, () -> service.execute(request));
    }

    @Test
    void should_throw_when_cycleAlreadyCompleted() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).build();
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(1L, "New", null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(existing));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }
}
```

**Step 2: Implementar UpdateCycleService**

```java
package com.safralogic.backend.modules.cycle.application.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateCycleService {

    private final CycleFindPort findPort;
    private final CycleSavePort savePort;

    public Cycle execute(UpdateCycleDomainRequest request) {
        log.info("Atualizando ciclo: id={}", request.cycleId());

        Cycle cycle = findPort.findById(request.cycleId())
                .orElseThrow(() -> new CycleNotFoundException(request.cycleId()));

        if (cycle.getStatus() == CycleStatus.COMPLETED) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_ALREADY_COMPLETED,
                    "Ciclo já encerrado: id=" + request.cycleId());
        }

        if (request.name() != null) {
            cycle.setName(request.name());
        }
        if (request.startDate() != null) {
            cycle.setStartDate(request.startDate());
        }
        if (request.status() == CycleStatus.COMPLETED) {
            cycle.setStatus(CycleStatus.COMPLETED);
            cycle.setEndDate(LocalDate.now());
        }

        Cycle updated = savePort.save(cycle);
        log.info("Ciclo atualizado: id={}, status={}", updated.getId(), updated.getStatus());
        return updated;
    }
}
```

**Step 3: Rodar testes**

```bash
./mvnw test -Dtest=UpdateCycleServiceTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: 4 testes passando

---

### Task 7e: DeleteCycleService (TDD)

**Step 1: Escrever o teste**

```java
package com.safralogic.backend.modules.cycle.application.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleDeletePort;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

@ExtendWith(MockitoExtension.class)
class DeleteCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @Mock private CycleDeletePort deletePort;
    @InjectMocks private DeleteCycleService service;

    @Test
    void should_deleteCycle_when_exists() {
        when(findPort.findById(1L)).thenReturn(Optional.of(Cycle.builder().id(1L).build()));
        service.execute(1L);
        verify(deletePort).deleteById(1L);
    }

    @Test
    void should_throw_when_notFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        assertThrows(CycleNotFoundException.class, () -> service.execute(99L));
        verify(deletePort, never()).deleteById(any());
    }
}
```

**Step 2: Implementar DeleteCycleService**

```java
package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.port.CycleDeletePort;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteCycleService {

    private final CycleFindPort findPort;
    private final CycleDeletePort deletePort;

    public void execute(Long id) {
        log.info("Deletando ciclo: id={}", id);
        findPort.findById(id).orElseThrow(() -> new CycleNotFoundException(id));
        deletePort.deleteById(id);
        log.info("Ciclo deletado: id={}", id);
    }
}
```

**Step 3: Rodar todos os service tests**

```bash
./mvnw test -Dtest="CreateCycleServiceTest,FindCycleServiceTest,ListCyclesServiceTest,UpdateCycleServiceTest,DeleteCycleServiceTest" -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: todos passando

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/application/service/
git add src/test/java/com/safralogic/backend/modules/cycle/application/service/
git commit -m "feat(cycle): add all cycle services with TDD"
```

---

## Task 8: Application — Facade

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/facade/CycleModuleFacade.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/application/facade/CycleModuleFacadeImpl.java`

**Step 1: CycleModuleFacade (interface)**

```java
package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleModuleFacade {

    Cycle createCycle(CreateCycleDomainRequest request);

    Cycle findCycleById(Long id);

    List<Cycle> listCyclesByField(Long fieldId);

    Cycle updateCycle(UpdateCycleDomainRequest request);

    void deleteCycle(Long id);
}
```

**Step 2: CycleModuleFacadeImpl**

```java
package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.*;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CycleModuleFacadeImpl implements CycleModuleFacade {

    private final CreateCycleService createCycleService;
    private final FindCycleService findCycleService;
    private final ListCyclesService listCyclesService;
    private final UpdateCycleService updateCycleService;
    private final DeleteCycleService deleteCycleService;

    @Override
    public Cycle createCycle(CreateCycleDomainRequest request) {
        log.info("Facade: criando ciclo. fieldId={}", request.fieldId());
        return createCycleService.execute(request);
    }

    @Override
    public Cycle findCycleById(Long id) {
        log.debug("Facade: buscando ciclo. id={}", id);
        return findCycleService.execute(id);
    }

    @Override
    public List<Cycle> listCyclesByField(Long fieldId) {
        log.debug("Facade: listando ciclos do talhao. fieldId={}", fieldId);
        return listCyclesService.execute(fieldId);
    }

    @Override
    public Cycle updateCycle(UpdateCycleDomainRequest request) {
        log.info("Facade: atualizando ciclo. id={}", request.cycleId());
        return updateCycleService.execute(request);
    }

    @Override
    public void deleteCycle(Long id) {
        log.info("Facade: deletando ciclo. id={}", id);
        deleteCycleService.execute(id);
    }
}
```

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/application/facade/
git commit -m "feat(cycle): add CycleModuleFacade and implementation"
```

---

## Task 9: API — DTOs, Mapper e Controller (com TDD)

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/cycle/api/dto/request/CreateCycleRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/api/dto/request/UpdateCycleRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/api/dto/response/CycleResponse.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/api/mapper/CycleApiMapper.java`
- Create: `src/main/java/com/safralogic/backend/modules/cycle/api/controller/CycleController.java`
- Create (test): `src/test/java/com/safralogic/backend/modules/cycle/api/controller/CycleControllerTest.java`

**Step 1: CreateCycleRequest**

```java
package com.safralogic.backend.modules.cycle.api.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload para iniciar um novo ciclo de cultura em um talhão")
public record CreateCycleRequest(

        @Schema(description = "Nome do ciclo", example = "Safra Soja 2025/26")
        @NotBlank(message = "Name is mandatory")
        @Size(max = 100, message = "Name must have a maximum of 100 characters")
        String name,

        @Schema(description = "Data de início do ciclo", example = "2025-10-01")
        @NotNull(message = "Start date is mandatory")
        LocalDate startDate
) {}
```

**Step 2: UpdateCycleRequest**

```java
package com.safralogic.backend.modules.cycle.api.dto.request;

import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload para editar ou encerrar um ciclo de cultura. Apenas campos informados serão atualizados.")
public record UpdateCycleRequest(

        @Schema(description = "Novo nome do ciclo (opcional)", example = "Safra Soja 2025/26 - Ajuste",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String name,

        @Schema(description = "Nova data de início (opcional)", example = "2025-10-15",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        LocalDate startDate,

        @Schema(description = "Novo status. Use COMPLETED para encerrar o ciclo.",
                example = "COMPLETED", allowableValues = {"COMPLETED"},
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        CycleStatus status
) {}
```

**Step 3: CycleResponse**

```java
package com.safralogic.backend.modules.cycle.api.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta contendo os dados de um ciclo de cultura")
public record CycleResponse(

        @Schema(description = "ID do ciclo", example = "1") Long id,

        @Schema(description = "ID do talhão associado", example = "5") Long fieldId,

        @Schema(description = "Nome do ciclo", example = "Safra Soja 2025/26") String name,

        @Schema(description = "Cultura plantada neste ciclo", example = "Soja") String culture,

        @Schema(description = "Data de início do ciclo", example = "2025-10-01") LocalDate startDate,

        @Schema(description = "Data de encerramento/colheita (null enquanto ativo)", example = "2026-03-15",
                nullable = true) LocalDate endDate,

        @Schema(description = "Status do ciclo", example = "ACTIVE") CycleStatus status,

        @Schema(description = "Data de criação do registro") LocalDateTime createdAt,

        @Schema(description = "Data da última atualização do registro") LocalDateTime updatedAt
) {}
```

**Step 4: CycleApiMapper**

```java
package com.safralogic.backend.modules.cycle.api.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

@Mapper(componentModel = "spring")
public interface CycleApiMapper {
    CycleResponse toResponse(Cycle cycle);
}
```

**Step 5: Escrever o teste do Controller ANTES de implementá-lo**

```java
package com.safralogic.backend.modules.cycle.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.cycle.api.dto.request.CreateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.request.UpdateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

@ExtendWith(MockitoExtension.class)
class CycleControllerTest {

    @Mock private CycleModuleFacade facade;
    @Mock private CycleApiMapper mapper;
    @InjectMocks private CycleController controller;

    @Test
    void should_createCycle_andReturn201() {
        CreateCycleRequest request = new CreateCycleRequest("Safra Soja 2025/26", LocalDate.of(2025, 10, 1));
        Cycle cycle = Cycle.builder().id(1L).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra Soja 2025/26", "Soja",
                LocalDate.of(2025, 10, 1), null, CycleStatus.ACTIVE, null, null);

        when(facade.createCycle(any())).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.createCycle(5L, request);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertEquals(1L, result.getBody().id());
    }

    @Test
    void should_findCycle_andReturn200() {
        Cycle cycle = Cycle.builder().id(1L).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra", "Soja", null, null, CycleStatus.ACTIVE, null, null);

        when(facade.findCycleById(1L)).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.findCycleById(1L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
    }

    @Test
    void should_listCycles_andReturn200() {
        List<Cycle> cycles = List.of(Cycle.builder().id(1L).build());
        CycleResponse response = new CycleResponse(1L, 5L, "Safra", "Soja", null, null, CycleStatus.ACTIVE, null, null);

        when(facade.listCyclesByField(5L)).thenReturn(cycles);
        when(mapper.toResponse(any())).thenReturn(response);

        ResponseEntity<List<CycleResponse>> result = controller.listCyclesByField(5L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(1, result.getBody().size());
    }

    @Test
    void should_updateCycle_andReturn200() {
        UpdateCycleRequest request = new UpdateCycleRequest(null, null, CycleStatus.COMPLETED);
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra", "Soja", null, LocalDate.now(), CycleStatus.COMPLETED, null, null);

        when(facade.updateCycle(any())).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.updateCycle(1L, request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(CycleStatus.COMPLETED, result.getBody().status());
    }

    @Test
    void should_deleteCycle_andReturn204() {
        doNothing().when(facade).deleteCycle(1L);

        ResponseEntity<Void> result = controller.deleteCycle(1L);

        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade).deleteCycle(1L);
    }
}
```

**Step 6: Rodar o teste — confirmar FAIL**

```bash
./mvnw test -Dtest=CycleControllerTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: FAIL (CycleController não existe)

**Step 7: Implementar CycleController**

```java
package com.safralogic.backend.modules.cycle.api.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.cycle.api.dto.request.CreateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.request.UpdateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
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

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Cycles", description = "Endpoints para gerenciamento de ciclos de cultura (safras) de um talhão")
public class CycleController {

    private final CycleModuleFacade cycleModuleFacade;
    private final CycleApiMapper cycleApiMapper;

    @PostMapping("/fields/{fieldId}/cycles")
    @Operation(summary = "Iniciar ciclo", description = "Inicia um novo ciclo de cultura para um talhão. A cultura é obtida automaticamente do talhão. Apenas um ciclo pode estar ativo por talhão.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ciclo criado com sucesso",
                    content = @Content(schema = @Schema(implementation = CycleResponse.class))),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe ciclo ativo para este talhão",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Talhão sem cultura definida",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CycleResponse> createCycle(
            @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId,
            @RequestBody @Valid CreateCycleRequest request) {

        log.info("Recebida requisicao de criacao de ciclo: fieldId={}", fieldId);

        CreateCycleDomainRequest domainRequest = new CreateCycleDomainRequest(
                fieldId, request.name(), request.startDate());

        Cycle saved = cycleModuleFacade.createCycle(domainRequest);
        CycleResponse response = cycleApiMapper.toResponse(saved);

        log.info("Ciclo criado com sucesso: id={}", saved.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/fields/{fieldId}/cycles")
    @Operation(summary = "Histórico de ciclos", description = "Retorna o histórico de ciclos de cultura de um talhão, ordenados do mais recente para o mais antigo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de ciclos retornada com sucesso"),
            @ApiResponse(responseCode = "500", description = "Erro interno do servidor",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<List<CycleResponse>> listCyclesByField(
            @Parameter(description = "ID do talhão", example = "1", required = true) @PathVariable Long fieldId) {

        log.debug("Recebida requisicao de listagem de ciclos: fieldId={}", fieldId);

        List<Cycle> cycles = cycleModuleFacade.listCyclesByField(fieldId);
        List<CycleResponse> response = cycles.stream().map(cycleApiMapper::toResponse).toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/cycles/{id}")
    @Operation(summary = "Buscar ciclo por ID", description = "Retorna os dados de um ciclo de cultura.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ciclo encontrado",
                    content = @Content(schema = @Schema(implementation = CycleResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ciclo não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CycleResponse> findCycleById(
            @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id) {

        log.debug("Recebida requisicao de busca de ciclo: id={}", id);

        Cycle cycle = cycleModuleFacade.findCycleById(id);
        return ResponseEntity.ok(cycleApiMapper.toResponse(cycle));
    }

    @PutMapping("/cycles/{id}")
    @Operation(summary = "Atualizar ou encerrar ciclo", description = "Atualiza dados do ciclo ou encerra-o (status=COMPLETED). Ao encerrar, a data de colheita é preenchida automaticamente com a data atual.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ciclo atualizado com sucesso",
                    content = @Content(schema = @Schema(implementation = CycleResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ciclo não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Ciclo já está encerrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CycleResponse> updateCycle(
            @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id,
            @RequestBody @Valid UpdateCycleRequest request) {

        log.info("Recebida requisicao de atualizacao de ciclo: id={}", id);

        UpdateCycleDomainRequest domainRequest = new UpdateCycleDomainRequest(
                id, request.name(), request.startDate(), request.status());

        Cycle updated = cycleModuleFacade.updateCycle(domainRequest);
        CycleResponse response = cycleApiMapper.toResponse(updated);

        log.info("Ciclo atualizado: id={}, status={}", id, updated.getStatus());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/cycles/{id}")
    @Operation(summary = "Remover ciclo", description = "Remove permanentemente um ciclo de cultura.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Ciclo removido com sucesso"),
            @ApiResponse(responseCode = "404", description = "Ciclo não encontrado",
                    content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Void> deleteCycle(
            @Parameter(description = "ID do ciclo", example = "1", required = true) @PathVariable Long id) {

        log.info("Recebida requisicao de remocao de ciclo: id={}", id);
        cycleModuleFacade.deleteCycle(id);
        log.info("Ciclo removido: id={}", id);
        return ResponseEntity.noContent().build();
    }
}
```

**Step 8: Rodar o teste do controller**

```bash
./mvnw test -Dtest=CycleControllerTest -Dsurefire.failIfNoSpecifiedTests=false
```
Esperado: 5 testes passando

**Step 9: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/cycle/api/
git add src/test/java/com/safralogic/backend/modules/cycle/api/
git commit -m "feat(cycle): add API layer with controller, DTOs, mapper and tests"
```

---

## Task 10: Verificação final

**Step 1: Rodar todos os testes do módulo cycle**

```bash
./mvnw test -Dtest="com.safralogic.backend.modules.cycle.**" -Dsurefire.failIfNoSpecifiedTests=false
```

**Step 2: Rodar a suite completa do projeto**

```bash
./mvnw test
```
Esperado: todos os testes existentes continuam passando. Não deve haver regressões.

**Step 3: Build completo (compila + testa)**

```bash
./mvnw clean package -DskipTests=false
```
Esperado: BUILD SUCCESS. MapStruct deve gerar as implementações dos mappers sem erro.

**Step 4: Verificar que FieldNotFoundException existe**

Antes de Task 7a, ler: `src/main/java/com/safralogic/backend/modules/field/application/exception/FieldNotFoundException.java`

Se não existir, substituir no `CreateCycleService`:
```java
// ao invés de FieldNotFoundException, usar:
throw new FieldBusinessException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", request.fieldId());
```
E no teste `CreateCycleServiceTest`, trocar `FieldNotFoundException.class` por `FieldBusinessException.class`.

**Step 5: Commit final**

```bash
git add -A
git commit -m "feat(cycle): complete cycle module implementation"
```

---

## Resumo de Arquivos

| Tipo | Quantidade |
|------|-----------|
| Arquivos criados (main) | 20 |
| Arquivos criados (test) | 6 |
| Arquivos modificados | 1 (`messages.properties`) |
| **Total** | **27** |

## Ordem de Implementação

```
Task 1 → Task 2 → Task 3 (domain layer)
Task 4 (exceptions)
Task 5 (infrastructure: JPA + mappers)
Task 6 (infrastructure: adapters)
Task 7a-e (services com TDD)
Task 8 (facade)
Task 9 (API: DTOs + mapper + controller com TDD)
Task 10 (verificação final)
```
