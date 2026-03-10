# Soft Delete — Observer Pattern + Composite Indexes

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Unificar a cascata de soft delete usando o padrão Observer (eventos Spring) em todos os níveis, adicionar índices compostos (fk, active) para performance, e corrigir/adicionar testes.

**Architecture:** Cada módulo publica um evento ao inativar suas entidades e não chama diretamente a facade do módulo vizinho. Listeners síncronos (@EventListener) garantem mesma transação e rollback completo. Os métodos `deactivate*By*` são removidos das facades, que ficam com responsabilidade única de CRUD.

**Tech Stack:** Spring Events (ApplicationEventPublisher / @EventListener), JPA @Index, Mockito (testes)

---

## Estado atual vs. target

```
ATUAL (inconsistente):
User Orchestrator → producerFacade.deactivateProducersByUserId()  ← chamada direta de facade
                  → agrlibFacade.deactivateLibrariesByUserId()     ← chamada direta de facade
DeactivateFarmsByProducerIdService → fieldFacade.deactivateFieldsByFarmId()  ← chamada direta
DeactivateFieldsByFarmIdService    → operationFacade.deactivateOperationsByFieldId()  ← chamada direta
DeleteFarmService  → fieldFacade.deactivateFieldsByFarmId()   ← chamada direta
DeleteFieldService → operationFacade.deactivateOperationsByFieldId()  ← chamada direta

TARGET (Observer pattern consistente):
UserDeletedEvent        → ProducerModule/UserDeletedEventListener
                        → AgrLibraryModule/UserDeletedEventListener
ProducerDeletedEvent    → FarmModule/ProducerDeletedEventListener    (já existe)
FarmDeletedEvent (NEW)  → FieldModule/FarmDeletedEventListener
FieldDeletedEvent (NEW) → OperationModule/FieldDeletedEventListener
```

---

## Task 1: Composite Indexes nas Entidades JPA

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/producer/infrastructure/repository/entity/ProducerJpaEntity.java:33`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/entity/FarmJpaEntity.java:33-35`
- Modify: `src/main/java/com/safralogic/backend/modules/field/infrastructure/repository/entity/FieldJpaEntity.java:30-32`
- Modify: `src/main/java/com/safralogic/backend/modules/operation/infrastructure/repository/entity/OperationJpaEntity.java:28-30`
- Modify: `src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/repository/entity/AgriculturalLibraryJpaEntity.java:31-33`

**Contexto:** O `@SQLRestriction("active = true")` adiciona `AND active = true` em toda query. Um índice simples em `field_id` não usa a coluna `active`, causando overhead no filtro. O índice composto `(field_id, active)` permite ao PostgreSQL localizar apenas registros ativos diretamente, de O(n) para O(log n) no filtro.

**Step 1: Modificar ProducerJpaEntity — adicionar @Table com índice composto**

```java
// ProducerJpaEntity.java — linha 32-33, substituir @Entity/@Table atuais
@Entity
@Table(name = "producers", indexes = {
        @Index(name = "idx_producers_user_id_active", columnList = "user_id, active")
})
@SQLRestriction("active = true")
```

**Step 2: Modificar FarmJpaEntity — substituir índice simples por composto**

```java
// FarmJpaEntity.java — linha 32-35, substituir @Table atual
@Entity
@Table(name = "farms", indexes = {
        @Index(name = "idx_farms_producer_id_active", columnList = "producer_id, active")
})
@SQLRestriction("active = true")
```

**Step 3: Modificar FieldJpaEntity — substituir índice simples por composto**

```java
// FieldJpaEntity.java — linha 29-32, substituir @Table atual
@Entity
@Table(name = "fields", indexes = {
        @Index(name = "idx_fields_farm_id_active", columnList = "farm_id, active")
})
@SQLRestriction("active = true")
```

**Step 4: Modificar OperationJpaEntity — substituir índice simples por composto**

```java
// OperationJpaEntity.java — linha 27-30, substituir @Table atual
@Entity
@Table(name = "operations", indexes = {
        @Index(name = "idx_operations_field_id_active", columnList = "field_id, active")
})
@SQLRestriction("active = true")
```

**Step 5: Modificar AgriculturalLibraryJpaEntity — substituir índice simples por composto**

```java
// AgriculturalLibraryJpaEntity.java — linha 31-33, substituir @Table atual
@Entity
@Table(name = "agricultural_library", indexes = {
        @Index(name = "idx_agricultural_library_user_id_active", columnList = "user_id, active")
})
@SQLRestriction("active = true")
```

**Step 6: Compilar para verificar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 7: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/producer/infrastructure/repository/entity/ProducerJpaEntity.java \
        src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/entity/FarmJpaEntity.java \
        src/main/java/com/safralogic/backend/modules/field/infrastructure/repository/entity/FieldJpaEntity.java \
        src/main/java/com/safralogic/backend/modules/operation/infrastructure/repository/entity/OperationJpaEntity.java \
        src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/repository/entity/AgriculturalLibraryJpaEntity.java
git commit -m "perf: replace single-column indexes with composite (fk, active) for soft-delete query optimization"
```

---

## Task 2: UserDeletedEvent — Desacoplar User → Producer/AgrLibrary

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/user/application/event/UserDeletedEvent.java`
- Create: `src/main/java/com/safralogic/backend/modules/producer/application/listener/UserDeletedEventListener.java`
- Create: `src/main/java/com/safralogic/backend/modules/agrilibrary/application/listener/UserDeletedEventListener.java`
- Modify: `src/main/java/com/safralogic/backend/modules/user/application/orchestrator/DeactivateUserOrchestrator.java`
- Modify: `src/main/java/com/safralogic/backend/modules/producer/application/facade/ProducerModuleFacade.java`
- Modify: `src/main/java/com/safralogic/backend/modules/producer/application/facade/ProducerModuleFacadeImpl.java`
- Modify: `src/main/java/com/safralogic/backend/modules/agrilibrary/application/facade/AgriculturalLibraryFacade.java`
- Modify: `src/main/java/com/safralogic/backend/modules/agrilibrary/application/facade/AgriculturalLibraryFacadeImpl.java`

**Step 1: Criar UserDeletedEvent**

```java
// src/main/java/com/safralogic/backend/modules/user/application/event/UserDeletedEvent.java
package com.safralogic.backend.modules.user.application.event;

/**
 * Evento publicado quando um usuário é inativado (soft delete).
 * Permite que módulos de Produtor e BibliotecaAgrícola reajam
 * sem acoplamento direto ao módulo User.
 *
 * @param userId ID Keycloak do usuário desativado
 */
public record UserDeletedEvent(String userId) {
}
```

**Step 2: Criar UserDeletedEventListener no módulo Producer**

```java
// src/main/java/com/safralogic/backend/modules/producer/application/listener/UserDeletedEventListener.java
package com.safralogic.backend.modules.producer.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.service.DeactivateProducersByUserIdService;
import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um usuário
 * e disparar a inativação em cascata dos produtores vinculados.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserDeletedEventListener {

    private final DeactivateProducersByUserIdService deactivateProducersByUserIdService;

    @EventListener
    public void onUserDeleted(UserDeletedEvent event) {
        log.info("Evento recebido: UserDeletedEvent para userId={}", event.userId());
        deactivateProducersByUserIdService.execute(event.userId());
        log.info("Inativacao em cascata dos produtores processada com sucesso para userId={}", event.userId());
    }
}
```

**Step 3: Criar UserDeletedEventListener no módulo AgrLibrary**

```java
// src/main/java/com/safralogic/backend/modules/agrilibrary/application/listener/UserDeletedEventListener.java
package com.safralogic.backend.modules.agrilibrary.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.application.service.DeactivateLibrariesByUserIdService;
import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um usuário
 * e disparar a inativação em cascata das bibliotecas agrícolas vinculadas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserDeletedEventListener {

    private final DeactivateLibrariesByUserIdService deactivateLibrariesByUserIdService;

    @EventListener
    public void onUserDeleted(UserDeletedEvent event) {
        log.info("Evento recebido: UserDeletedEvent para userId={} (agrilibrary)", event.userId());
        deactivateLibrariesByUserIdService.execute(event.userId());
        log.info("Inativacao em cascata das bibliotecas processada com sucesso para userId={}", event.userId());
    }
}
```

**Step 4: Modificar DeactivateUserOrchestrator — remover facades, publicar evento**

```java
// DeactivateUserOrchestrator.java — substituir o arquivo inteiro
package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateUserOrchestrator {

    private final UserSavePort userSavePort;
    private final IdentityProviderPort identityProviderPort;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void execute(User user) {
        identityProviderPort.deactivateUser(user.getKeycloakId());

        user.deactivate();
        userSavePort.save(user);

        log.info("Publicando UserDeletedEvent para cascata: userId={}", user.getKeycloakId());
        eventPublisher.publishEvent(new UserDeletedEvent(user.getKeycloakId()));

        log.info("Usuário desativado com sucesso (soft delete e cascata): userId={}, username={}",
                user.getKeycloakId(), user.getUsername());
    }
}
```

**Step 5: Remover deactivateProducersByUserId de ProducerModuleFacade**

```java
// ProducerModuleFacade.java — remover o método (linhas 69-74):
// REMOVER:
void deactivateProducersByUserId(String userId);
```

**Step 6: Remover deactivateProducersByUserId de ProducerModuleFacadeImpl**

```java
// ProducerModuleFacadeImpl.java — remover campo e método:
// REMOVER campo:
private final DeactivateProducersByUserIdService deactivateProducersByUserIdService;
// REMOVER método:
@Override
public void deactivateProducersByUserId(String userId) { ... }
```

**Step 7: Remover deactivateLibrariesByUserId de AgriculturalLibraryFacade**

```java
// AgriculturalLibraryFacade.java — remover a linha:
// REMOVER:
void deactivateLibrariesByUserId(String userId);
```

**Step 8: Remover deactivateLibrariesByUserId de AgriculturalLibraryFacadeImpl**

```java
// AgriculturalLibraryFacadeImpl.java — remover campo e método:
// REMOVER campo:
private final DeactivateLibrariesByUserIdService deactivateByUserIdService;
// REMOVER método:
@Override
public void deactivateLibrariesByUserId(String userId) { ... }
```

**Step 9: Compilar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS (sem references a métodos removidos)

**Step 10: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/user/application/event/UserDeletedEvent.java \
        src/main/java/com/safralogic/backend/modules/producer/application/listener/UserDeletedEventListener.java \
        src/main/java/com/safralogic/backend/modules/agrilibrary/application/listener/UserDeletedEventListener.java \
        src/main/java/com/safralogic/backend/modules/user/application/orchestrator/DeactivateUserOrchestrator.java \
        src/main/java/com/safralogic/backend/modules/producer/application/facade/ProducerModuleFacade.java \
        src/main/java/com/safralogic/backend/modules/producer/application/facade/ProducerModuleFacadeImpl.java \
        src/main/java/com/safralogic/backend/modules/agrilibrary/application/facade/AgriculturalLibraryFacade.java \
        src/main/java/com/safralogic/backend/modules/agrilibrary/application/facade/AgriculturalLibraryFacadeImpl.java
git commit -m "feat: introduce UserDeletedEvent to decouple User→Producer/AgrLibrary cascade"
```

---

## Task 3: FarmDeletedEvent — Desacoplar Farm → Field

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/farm/application/event/FarmDeletedEvent.java`
- Create: `src/main/java/com/safralogic/backend/modules/field/application/listener/FarmDeletedEventListener.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/application/service/DeactivateFarmsByProducerIdService.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/application/service/DeleteFarmService.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacade.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacadeImpl.java`
- Modify: `src/main/java/com/safralogic/backend/modules/field/application/facade/FieldModuleFacade.java`
- Modify: `src/main/java/com/safralogic/backend/modules/field/application/facade/FieldModuleFacadeImpl.java`

**Step 1: Criar FarmDeletedEvent**

```java
// src/main/java/com/safralogic/backend/modules/farm/application/event/FarmDeletedEvent.java
package com.safralogic.backend.modules.farm.application.event;

/**
 * Evento publicado quando uma fazenda é inativada (soft delete).
 * Permite que o módulo de Talhão reaja sem acoplamento direto ao módulo Farm.
 *
 * @param farmId ID da fazenda desativada
 * @param userId ID do usuário que originou a ação
 */
public record FarmDeletedEvent(Long farmId, String userId) {
}
```

**Step 2: Criar FarmDeletedEventListener no módulo Field**

```java
// src/main/java/com/safralogic/backend/modules/field/application/listener/FarmDeletedEventListener.java
package com.safralogic.backend.modules.field.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de uma fazenda
 * e disparar a inativação em cascata dos talhões vinculados.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FarmDeletedEventListener {

    private final DeactivateFieldsByFarmIdService deactivateFieldsByFarmIdService;

    @EventListener
    public void onFarmDeleted(FarmDeletedEvent event) {
        log.info("Evento recebido: FarmDeletedEvent para farmId={}, userId={}", event.farmId(), event.userId());
        deactivateFieldsByFarmIdService.execute(event.farmId(), event.userId());
        log.info("Inativacao em cascata dos talhoes processada com sucesso para farmId={}", event.farmId());
    }
}
```

**Step 3: Modificar DeactivateFarmsByProducerIdService — trocar facade por evento**

```java
// DeactivateFarmsByProducerIdService.java — substituir o arquivo inteiro
package com.safralogic.backend.modules.farm.application.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateFarmsByProducerIdService {

    private final FarmFindPort findPort;
    private final FarmSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    public void execute(Long producerId, String userId) {
        log.info("Iniciando inativacao em cascata de fazendas para o produtor: producerId={}, userId={}", producerId, userId);

        List<Farm> farms = findPort.findByProducerId(producerId, userId);

        if (farms.isEmpty()) {
            log.info("Nenhuma fazenda encontrada para inativar. producerId={}", producerId);
            return;
        }

        int count = 0;
        for (Farm farm : farms) {
            farm.deactivate();
            savePort.save(farm);

            log.info("Publicando evento de inativacao para fazenda: id={}, userId={}", farm.getId(), userId);
            eventPublisher.publishEvent(new FarmDeletedEvent(farm.getId(), userId));

            count++;
        }

        log.info("Inativadas {} fazendas (e eventos de cascata publicados) do produtor: producerId={}", count, producerId);
    }
}
```

**Step 4: Modificar DeleteFarmService — trocar facade por evento**

```java
// DeleteFarmService.java — substituir o arquivo inteiro
package com.safralogic.backend.modules.farm.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteFarmService {

    private final FarmFindPort findPort;
    private final FarmSavePort savePort;
    private final ProducerModuleFacade producerModuleFacade;
    private final ApplicationEventPublisher eventPublisher;

    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de fazenda: id={}, userId={}", id, userId);

        Farm farm = findPort.findById(id, userId)
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", id));

        producerModuleFacade.findProducerById(farm.getProducerId(), userId);

        farm.deactivate();
        savePort.save(farm);

        log.info("Publicando FarmDeletedEvent para cascata de talhoes: farmId={}, userId={}", farm.getId(), userId);
        eventPublisher.publishEvent(new FarmDeletedEvent(farm.getId(), userId));

        log.info("Fazenda desativada com sucesso (incluindo talhoes vinculados): id={}", id);
    }
}
```

**Step 5: Remover deactivateFarmsByProducerId de FarmModuleFacade**

```java
// FarmModuleFacade.java — remover o método (linhas 58-64):
// REMOVER:
void deactivateFarmsByProducerId(Long producerId, String userId);
```

**Step 6: Remover deactivateFarmsByProducerId de FarmModuleFacadeImpl**

```java
// FarmModuleFacadeImpl.java — remover campo e método:
// REMOVER campo:
private final DeactivateFarmsByProducerIdService deactivateFarmsByProducerIdService;
// REMOVER método:
@Override
public void deactivateFarmsByProducerId(Long producerId, String userId) { ... }
```

**Step 7: Remover deactivateFieldsByFarmId de FieldModuleFacade**

```java
// FieldModuleFacade.java — remover a linha:
// REMOVER:
void deactivateFieldsByFarmId(Long farmId, String userId);
```

**Step 8: Remover deactivateFieldsByFarmId de FieldModuleFacadeImpl**

```java
// FieldModuleFacadeImpl.java — remover campo e método:
// REMOVER campo:
private final DeactivateFieldsByFarmIdService deactivateFieldsByFarmIdService;
// REMOVER método:
@Override
public void deactivateFieldsByFarmId(Long farmId, String userId) { ... }
```

**Step 9: Compilar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 10: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/farm/application/event/FarmDeletedEvent.java \
        src/main/java/com/safralogic/backend/modules/field/application/listener/FarmDeletedEventListener.java \
        src/main/java/com/safralogic/backend/modules/farm/application/service/DeactivateFarmsByProducerIdService.java \
        src/main/java/com/safralogic/backend/modules/farm/application/service/DeleteFarmService.java \
        src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacade.java \
        src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacadeImpl.java \
        src/main/java/com/safralogic/backend/modules/field/application/facade/FieldModuleFacade.java \
        src/main/java/com/safralogic/backend/modules/field/application/facade/FieldModuleFacadeImpl.java
git commit -m "feat: introduce FarmDeletedEvent to decouple Farm→Field cascade"
```

---

## Task 4: FieldDeletedEvent — Desacoplar Field → Operation

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/field/application/event/FieldDeletedEvent.java`
- Create: `src/main/java/com/safralogic/backend/modules/operation/application/listener/FieldDeletedEventListener.java`
- Modify: `src/main/java/com/safralogic/backend/modules/field/application/service/DeactivateFieldsByFarmIdService.java`
- Modify: `src/main/java/com/safralogic/backend/modules/field/application/service/DeleteFieldService.java`
- Modify: `src/main/java/com/safralogic/backend/modules/operation/application/facade/OperationModuleFacade.java`
- Modify: `src/main/java/com/safralogic/backend/modules/operation/application/facade/OperationModuleFacadeImpl.java`

**Step 1: Criar FieldDeletedEvent**

```java
// src/main/java/com/safralogic/backend/modules/field/application/event/FieldDeletedEvent.java
package com.safralogic.backend.modules.field.application.event;

/**
 * Evento publicado quando um talhão é inativado (soft delete).
 * Permite que o módulo de Operações reaja sem acoplamento direto ao módulo Field.
 *
 * @param fieldId ID do talhão desativado
 * @param userId  ID do usuário que originou a ação
 */
public record FieldDeletedEvent(Long fieldId, String userId) {
}
```

**Step 2: Criar FieldDeletedEventListener no módulo Operation**

```java
// src/main/java/com/safralogic/backend/modules/operation/application/listener/FieldDeletedEventListener.java
package com.safralogic.backend.modules.operation.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.operation.application.service.DeactivateOperationsByFieldIdService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um talhão
 * e disparar a inativação em cascata das operações vinculadas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldDeletedEventListener {

    private final DeactivateOperationsByFieldIdService deactivateOperationsByFieldIdService;

    @EventListener
    public void onFieldDeleted(FieldDeletedEvent event) {
        log.info("Evento recebido: FieldDeletedEvent para fieldId={}, userId={}", event.fieldId(), event.userId());
        deactivateOperationsByFieldIdService.execute(event.fieldId(), event.userId());
        log.info("Inativacao em cascata das operacoes processada com sucesso para fieldId={}", event.fieldId());
    }
}
```

**Step 3: Modificar DeactivateFieldsByFarmIdService — trocar facade por evento**

```java
// DeactivateFieldsByFarmIdService.java — substituir o arquivo inteiro
package com.safralogic.backend.modules.field.application.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateFieldsByFarmIdService {

    private final FieldFindPort findPort;
    private final FieldSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    public void execute(Long farmId, String userId) {
        log.info("Iniciando inativacao em cascata de talhoes para a fazenda: farmId={}, userId={}", farmId, userId);

        List<Field> fields = findPort.findByFarmId(farmId);

        if (fields.isEmpty()) {
            log.info("Nenhum talhao encontrado para inativar. farmId={}", farmId);
            return;
        }

        int count = 0;
        for (Field field : fields) {
            field.deactivate();
            savePort.save(field);

            log.info("Publicando evento de inativacao para talhao: id={}, userId={}", field.getId(), userId);
            eventPublisher.publishEvent(new FieldDeletedEvent(field.getId(), userId));

            count++;
        }

        log.info("Inativados {} talhoes (e eventos de cascata publicados) da fazenda: farmId={}", count, farmId);
    }
}
```

**Step 4: Modificar DeleteFieldService — trocar facade por evento**

```java
// DeleteFieldService.java — substituir o arquivo inteiro
package com.safralogic.backend.modules.field.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteFieldService {

    private final FieldFindPort findPort;
    private final FieldSavePort savePort;
    private final FarmFindPort farmFindPort;
    private final ApplicationEventPublisher eventPublisher;

    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de talhao: id={}, userId={}", id, userId);

        Field field = findPort.findById(id)
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id));

        farmFindPort.findById(field.getFarmId(), userId)
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", field.getFarmId()));

        field.deactivate();
        savePort.save(field);

        log.info("Publicando FieldDeletedEvent para cascata de operacoes: fieldId={}, userId={}", field.getId(), userId);
        eventPublisher.publishEvent(new FieldDeletedEvent(field.getId(), userId));

        log.info("Talhao desativado com sucesso (incluindo operacoes vinculadas): id={}", id);
    }
}
```

**Step 5: Remover deactivateOperationsByFieldId de OperationModuleFacade**

```java
// OperationModuleFacade.java — remover a linha:
// REMOVER:
void deactivateOperationsByFieldId(Long fieldId, String userId);
```

**Step 6: Remover deactivateOperationsByFieldId de OperationModuleFacadeImpl**

```java
// OperationModuleFacadeImpl.java — remover campo e método:
// REMOVER campo:
private final DeactivateOperationsByFieldIdService deactivateOperationsByFieldIdService;
// REMOVER método:
@Override
public void deactivateOperationsByFieldId(Long fieldId, String userId) { ... }
```

**Step 7: Compilar**

```bash
./mvnw compile -q
```
Expected: BUILD SUCCESS

**Step 8: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/field/application/event/FieldDeletedEvent.java \
        src/main/java/com/safralogic/backend/modules/operation/application/listener/FieldDeletedEventListener.java \
        src/main/java/com/safralogic/backend/modules/field/application/service/DeactivateFieldsByFarmIdService.java \
        src/main/java/com/safralogic/backend/modules/field/application/service/DeleteFieldService.java \
        src/main/java/com/safralogic/backend/modules/operation/application/facade/OperationModuleFacade.java \
        src/main/java/com/safralogic/backend/modules/operation/application/facade/OperationModuleFacadeImpl.java
git commit -m "feat: introduce FieldDeletedEvent to decouple Field→Operation cascade"
```

---

## Task 5: Corrigir e Adicionar Testes

**Files:**
- Modify: `src/test/java/com/safralogic/backend/modules/farm/application/service/DeleteFarmServiceTest.java`
- Modify: `src/test/java/com/safralogic/backend/modules/field/application/service/DeleteFieldServiceTest.java`
- Modify: `src/test/java/com/safralogic/backend/modules/field/application/facade/FieldModuleFacadeImplTest.java`
- Create: `src/test/java/com/safralogic/backend/modules/farm/application/service/DeactivateFarmsByProducerIdServiceTest.java`
- Create: `src/test/java/com/safralogic/backend/modules/field/application/service/DeactivateFieldsByFarmIdServiceTest.java`
- Create: `src/test/java/com/safralogic/backend/modules/farm/application/listener/FarmDeletedEventListenerTest.java`
- Create: `src/test/java/com/safralogic/backend/modules/field/application/listener/FieldDeletedEventListenerTest.java`

**Step 1: Corrigir DeleteFarmServiceTest**

Substituir: remover FieldModuleFacade, adicionar ApplicationEventPublisher, verificar publishEvent.

```java
package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

@ExtendWith(MockitoExtension.class)
class DeleteFarmServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private FarmSavePort savePort;

    @Mock
    private ProducerModuleFacade producerModuleFacade;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeleteFarmService deleteFarmService;

    @Test
    @DisplayName("Deve desativar fazenda com sucesso e publicar FarmDeletedEvent")
    void should_deactivate_farm_and_publish_event_when_farm_exists() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(producerModuleFacade.findProducerById(farm.getProducerId(), "user-test"))
                .thenReturn(Producer.builder().id(farm.getProducerId()).build());

        ArgumentCaptor<FarmDeletedEvent> eventCaptor = ArgumentCaptor.forClass(FarmDeletedEvent.class);

        // Act
        deleteFarmService.execute(1L, "user-test");

        // Assert
        assertFalse(farm.isActive());
        verify(savePort, times(1)).save(any(Farm.class));
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        FarmDeletedEvent publishedEvent = eventCaptor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(farm.getId(), publishedEvent.farmId());
        org.junit.jupiter.api.Assertions.assertEquals("user-test", publishedEvent.userId());
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException quando fazenda não existe ou está inativa")
    void should_throw_farm_not_found_when_farm_does_not_exist() {
        // Arrange
        when(findPort.findById(99L, "user-test")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> deleteFarmService.execute(99L, "user-test"));
        verify(savePort, never()).save(any(Farm.class));
        verify(eventPublisher, never()).publishEvent(any());
    }
}
```

**Step 2: Corrigir DeleteFieldServiceTest**

```java
package com.safralogic.backend.modules.field.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

@ExtendWith(MockitoExtension.class)
class DeleteFieldServiceTest {

    @Mock
    private FieldFindPort findPort;

    @Mock
    private FieldSavePort savePort;

    @Mock
    private FarmFindPort farmFindPort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeleteFieldService service;

    @Test
    void should_deactivateField_and_publish_event_when_foundAndFarmActive() {
        Field field = Field.builder().id(1L).farmId(2L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.of(Farm.builder().id(2L).build()));

        ArgumentCaptor<FieldDeletedEvent> eventCaptor = ArgumentCaptor.forClass(FieldDeletedEvent.class);

        service.execute(1L, "user-test");

        assertFalse(field.isActive());
        verify(farmFindPort).findById(2L, "user-test");
        verify(savePort).save(field);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        FieldDeletedEvent published = eventCaptor.getValue();
        assertEquals(1L, published.fieldId());
        assertEquals("user-test", published.userId());
    }

    @Test
    void should_throwFieldNotFound_when_fieldDoesNotExist() {
        when(findPort.findById(1L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-test"));
        verify(farmFindPort, never()).findById(any(), any());
        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void should_throwFarmNotFound_when_farmInactive() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> service.execute(1L, "user-test"));
        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
```

**Step 3: Corrigir FieldModuleFacadeImplTest — remover mock de DeactivateFieldsByFarmIdService**

```java
// FieldModuleFacadeImplTest.java — remover as linhas:
// REMOVER:
@Mock
private DeactivateFieldsByFarmIdService deactivateFieldsByFarmIdService;
```

**Step 4: Criar DeactivateFarmsByProducerIdServiceTest**

```java
package com.safralogic.backend.modules.farm.application.service;

import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class DeactivateFarmsByProducerIdServiceTest {

    @Mock
    private FarmFindPort findPort;
    @Mock
    private FarmSavePort savePort;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateFarmsByProducerIdService service;

    @Test
    void should_deactivateAllFarmsAndPublishEvents_when_farmsExist() {
        Farm farm1 = Farm.builder().id(1L).active(true).producerId(10L).build();
        Farm farm2 = Farm.builder().id(2L).active(true).producerId(10L).build();
        when(findPort.findByProducerId(10L, "user-test")).thenReturn(List.of(farm1, farm2));

        service.execute(10L, "user-test");

        assertFalse(farm1.isActive());
        assertFalse(farm2.isActive());
        verify(savePort, times(2)).save(any(Farm.class));

        ArgumentCaptor<FarmDeletedEvent> captor = ArgumentCaptor.forClass(FarmDeletedEvent.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        List<FarmDeletedEvent> events = captor.getAllValues();
        assertTrue(events.stream().anyMatch(e -> e.farmId().equals(1L) && e.userId().equals("user-test")));
        assertTrue(events.stream().anyMatch(e -> e.farmId().equals(2L) && e.userId().equals("user-test")));
    }

    @Test
    void should_doNothing_when_noFarmsFound() {
        when(findPort.findByProducerId(99L, "user-test")).thenReturn(List.of());

        service.execute(99L, "user-test");

        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
```

**Step 5: Criar DeactivateFieldsByFarmIdServiceTest**

```java
package com.safralogic.backend.modules.field.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

@ExtendWith(MockitoExtension.class)
class DeactivateFieldsByFarmIdServiceTest {

    @Mock
    private FieldFindPort findPort;
    @Mock
    private FieldSavePort savePort;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateFieldsByFarmIdService service;

    @Test
    void should_deactivateAllFieldsAndPublishEvents_when_fieldsExist() {
        Field field1 = Field.builder().id(1L).active(true).farmId(5L).build();
        Field field2 = Field.builder().id(2L).active(true).farmId(5L).build();
        when(findPort.findByFarmId(5L)).thenReturn(List.of(field1, field2));

        service.execute(5L, "user-test");

        assertFalse(field1.isActive());
        assertFalse(field2.isActive());
        verify(savePort, times(2)).save(any(Field.class));

        ArgumentCaptor<FieldDeletedEvent> captor = ArgumentCaptor.forClass(FieldDeletedEvent.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        List<FieldDeletedEvent> events = captor.getAllValues();
        assertTrue(events.stream().anyMatch(e -> e.fieldId().equals(1L) && e.userId().equals("user-test")));
        assertTrue(events.stream().anyMatch(e -> e.fieldId().equals(2L) && e.userId().equals("user-test")));
    }

    @Test
    void should_doNothing_when_noFieldsFound() {
        when(findPort.findByFarmId(99L)).thenReturn(List.of());

        service.execute(99L, "user-test");

        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
```

**Step 6: Criar FarmDeletedEventListenerTest**

```java
package com.safralogic.backend.modules.farm.application.listener;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;

// Nota: FarmDeletedEventListener está no módulo field, não farm.
// O listener correto fica em field.application.listener
```

Wait — `FarmDeletedEventListener` está em `field.application.listener`. Corrigindo o pacote do teste:

```java
package com.safralogic.backend.modules.field.application.listener;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;

@ExtendWith(MockitoExtension.class)
class FarmDeletedEventListenerTest {

    @Mock
    private DeactivateFieldsByFarmIdService deactivateFieldsByFarmIdService;

    @InjectMocks
    private FarmDeletedEventListener listener;

    @Test
    void should_callDeactivateService_when_eventReceived() {
        FarmDeletedEvent event = new FarmDeletedEvent(10L, "user-test");

        listener.onFarmDeleted(event);

        verify(deactivateFieldsByFarmIdService, times(1)).execute(10L, "user-test");
    }
}
```

**Step 7: Criar FieldDeletedEventListenerTest**

```java
package com.safralogic.backend.modules.operation.application.listener;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.operation.application.service.DeactivateOperationsByFieldIdService;

@ExtendWith(MockitoExtension.class)
class FieldDeletedEventListenerTest {

    @Mock
    private DeactivateOperationsByFieldIdService deactivateOperationsByFieldIdService;

    @InjectMocks
    private FieldDeletedEventListener listener;

    @Test
    void should_callDeactivateService_when_eventReceived() {
        FieldDeletedEvent event = new FieldDeletedEvent(20L, "user-test");

        listener.onFieldDeleted(event);

        verify(deactivateOperationsByFieldIdService, times(1)).execute(20L, "user-test");
    }
}
```

**Step 8: Rodar todos os testes**

```bash
./mvnw test -q
```
Expected: BUILD SUCCESS, todos os testes passando

**Step 9: Commit**

```bash
git add src/test/java/com/safralogic/backend/modules/farm/application/service/DeleteFarmServiceTest.java \
        src/test/java/com/safralogic/backend/modules/field/application/service/DeleteFieldServiceTest.java \
        src/test/java/com/safralogic/backend/modules/field/application/facade/FieldModuleFacadeImplTest.java \
        src/test/java/com/safralogic/backend/modules/farm/application/service/DeactivateFarmsByProducerIdServiceTest.java \
        src/test/java/com/safralogic/backend/modules/field/application/service/DeactivateFieldsByFarmIdServiceTest.java \
        src/test/java/com/safralogic/backend/modules/field/application/listener/FarmDeletedEventListenerTest.java \
        src/test/java/com/safralogic/backend/modules/operation/application/listener/FieldDeletedEventListenerTest.java
git commit -m "test: fix and add tests for event-driven cascade chain"
```
