# Visit Module Design

**Data:** 2026-03-19
**Módulo:** `modules/visit`
**Objetivo:** Implementar persistência e gestão de Visitas Técnicas realizadas por agrônomos nos talhões.

---

## Decisões de Design

| Decisão | Escolha | Razão |
|---------|---------|-------|
| Lifecycle | `VisitStatus` enum (OPEN/FINALIZED) | Consistente com `CycleStatus`, evita estados inválidos |
| Soft delete | `active` boolean + `@SQLRestriction("active = true")` | Padrão do projeto (Field, Farm) |
| `horaInicio` | `LocalTime.now()` automático no POST | UX: captura o momento exato do início |
| `horaFim` | `LocalTime.now()` automático no `PUT /visits/{id}/finalize` | Padrão do projeto (CompleteCycleService) |
| `cycleId` | Resolvido automaticamente via `CycleFindPort.findActiveByFieldId` | Não exige conhecimento do cycleId pelo frontend |
| `diagnosticos` | `String` TEXT no banco (JSON serializado via ObjectMapper, com desnormalização do AgriLibrary) | Preserva nome/tipo mesmo se item for deletado do catálogo |
| `fotos` | `String` TEXT no banco (JSON array de URLs MinIO) | Armazena apenas referências, não binários |
| `usuarioId` | `String` (UUID Keycloak via `jwt.getSubject()`) | Padrão do projeto (OperationController) |

---

## Domínio

### `Visit` (domain entity — POJO puro)

```
id (Long)
fieldId (Long)
cycleId (Long)
title (String)
date (LocalDate)
horaInicio (LocalTime)
horaFim (LocalTime — nullable)
diagnostico (String — texto livre)
atividades (String — texto livre)
diagnosticos (String — JSON: List<DiagnosticoItem>)
proximasEtapas (String)
fotos (String — JSON: List<URL>)
usuarioId (String — UUID Keycloak)
status (VisitStatus)
active (boolean, default=true)
createdAt (LocalDateTime)
updatedAt (LocalDateTime)
deactivatedAt (LocalDateTime — nullable)

deactivate() → active=false, deactivatedAt=LocalDateTime.now()
finalize()   → status=FINALIZED, horaFim=LocalTime.now()
```

### `VisitStatus` enum
```
OPEN       — visita em andamento (só horaInicio)
FINALIZED  — visita encerrada (horaFim preenchido)
```

### `VisitErrorCode` enum
```
VISIT_NOT_FOUND                  → "visit.not-found"
VISIT_NO_ACTIVE_CYCLE            → "visit.no-active-cycle"
VISIT_ALREADY_FINALIZED          → "visit.already-finalized"
VISIT_AGRILIBRARY_ITEM_NOT_FOUND → "visit.agrilibrary-item-not-found"
VISIT_CREATE_FAILED              → "visit.create-failed"
VISIT_READ_FAILED                → "visit.read-failed"
VISIT_UPDATE_FAILED              → "visit.update-failed"
VISIT_PHOTO_UPLOAD_FAILED        → "visit.photo-upload-failed"
```

### `DiagnosticoItem` (domain DTO — desnormalizado)
```
agrilibraryId (Long   — referência ao item do catálogo)
nome          (String — copiado do AgriLibrary no momento da criação)
tipo          (String — copiado do AgriLibrary: "PEST", "DISEASE", "DEFICIENCY")
nivel         (String — definido pelo agrônomo: "BAIXO", "MEDIO", "ALTO")
```

**Fluxo no frontend:**
1. Usuário digita "lagarta" → frontend chama `GET /api/v1/agricultural-libraries?name=lagarta`
2. Seleciona "Lagarta-do-cartucho (PEST)" da lista → obtém o `agrilibraryId`
3. Define o `nivel` (BAIXO/MEDIO/ALTO)
4. Envia `{ agrilibraryId, nivel }` no `diagnosticos` do POST /visits

**Fluxo no backend (CreateVisitService / UpdateVisitService):**
- Para cada item: chama `FindAgriLibraryPort.findByIdAndUserId(agrilibraryId, usuarioId)`
- Se não encontrado → lança `VISIT_AGRILIBRARY_ITEM_NOT_FOUND` (404)
- Desnormaliza: copia `nome` e `tipo` do item encontrado
- Serializa `List<DiagnosticoItem>` → JSON string para armazenar no banco

### Ports
```
VisitSavePort  → save(Visit): Visit
VisitFindPort  → findById(Long): Optional<Visit>
VisitListPort  → findAllByFieldId(Long, Pageable): Page<Visit>
```

### Domain DTOs
```
CreateVisitDomainRequest(fieldId, usuarioId, title, date, diagnostico,
                         atividades, List<DiagnosticoItem> diagnosticos, proximasEtapas)
UpdateVisitDomainRequest(id, title, diagnostico, atividades,
                         List<DiagnosticoItem> diagnosticos, proximasEtapas)
FinalizeVisitDomainRequest(id)
```

---

## Application

### Services

| Service | Responsabilidade |
|---------|-----------------|
| `CreateVisitService` | Valida field + ciclo ativo, seta horaInicio, serializa diagnosticos, salva |
| `FinalizeVisitService` | Valida OPEN, chama `visit.finalize()`, salva |
| `FindVisitService` | Busca por ID, lança VisitNotFoundException se ausente |
| `ListVisitsService` | Lista paginada por fieldId |
| `UpdateVisitService` | Partial update dos campos fornecidos |
| `DeleteVisitService` | Soft delete via `visit.deactivate()` |
| `UploadVisitPhotoService` | Upload MinIO, append URL no JSON fotos, salva |

### Regras de negócio

**CREATE:**
1. `FieldFindPort.findById(fieldId)` → 404 se não existir
2. `CycleFindPort.findActiveByFieldId(fieldId)` → 422 (`VISIT_NO_ACTIVE_CYCLE`) se não houver ciclo ativo
3. Para cada `DiagnosticoItemRequest(agrilibraryId, nivel)`: chama `FindAgriLibraryPort.findByIdAndUserId(agrilibraryId, usuarioId)` → 404 (`VISIT_AGRILIBRARY_ITEM_NOT_FOUND`) se não existir; desnormaliza `nome` e `tipo`
4. `horaInicio = LocalTime.now()`, `status = OPEN`, `cycleId` do ciclo ativo
5. Serializa `List<DiagnosticoItem>` → JSON string via `ObjectMapper`
6. Salva via `VisitSavePort`

**FINALIZE:**
1. `findById` → 404 se não existir
2. Se `status == FINALIZED` → 409 (`VISIT_ALREADY_FINALIZED`)
3. `visit.finalize()` → `horaFim = LocalTime.now()`, `status = FINALIZED`
4. Salva

**UPDATE (partial):**
1. `findById` → 404 se não existir
2. Atualiza apenas campos não-nulos do request
3. Serializa diagnosticos se fornecido
4. Salva

**DELETE:**
1. `findById` → 404 se não existir
2. `visit.deactivate()` → `active=false`, `deactivatedAt=now()`
3. Salva → retorna 204

**UPLOAD PHOTO:**
1. `findById` → 404 se não existir
2. Valida `status == OPEN` (ou permite em FINALIZED também — flexível)
3. `MinioStorageService.upload(file)` → fileName
4. Constrói URL e faz append no JSON `fotos`
5. Salva → retorna `VisitResponse` atualizado

### Facade
```
VisitModuleFacade (interface)
VisitModuleFacadeImpl (implementação — agrega os 7 services)
```

### Exceções
```
VisitBusinessException extends BusinessException
  VISIT_NO_ACTIVE_CYCLE            → 422
  VISIT_ALREADY_FINALIZED          → 409
  VISIT_AGRILIBRARY_ITEM_NOT_FOUND → 404
  VISIT_CREATE_FAILED              → 500
  VISIT_READ_FAILED                → 500
  VISIT_UPDATE_FAILED              → 500
  VISIT_PHOTO_UPLOAD_FAILED        → 500

VisitNotFoundException extends BusinessException
  VISIT_NOT_FOUND → 404
```

---

## Infraestrutura

### `VisitJpaEntity`
```
@Entity @Table(name = "visits")
@SQLRestriction("active = true")
@Index("idx_visits_field_id_active", columnList = "field_id, active")
@Index("idx_visits_cycle_id", columnList = "cycle_id")

field  @ManyToOne(LAZY) → FieldJpaEntity
cycle  @ManyToOne(LAZY) → CycleJpaEntity
title, date, horaInicio, horaFim (nullable)
diagnostico, atividades, diagnosticos, proximasEtapas, fotos → @Column(columnDefinition="TEXT")
usuarioId (String)
status @Enumerated(STRING)
active @Builder.Default=true
createdAt (@PrePersist), updatedAt (@PreUpdate), deactivatedAt
```

### `VisitRepository`
```java
Page<VisitJpaEntity> findAllByFieldId(Long fieldId, Pageable pageable);
```

### Mappers (MapStruct)
```
VisitPersistenceMapper:
  toJpaEntity(Visit)        → @Mapping field←fieldId, cycle←cycleId
  toDomainEntity(VisitJpaEntity) → @Mapping fieldId←field.id, cycleId←cycle.id

VisitApiMapper:
  toResponse(Visit) → VisitResponse
```

### Adapters
```
VisitPersistenceAdapter implements VisitSavePort
VisitQueryAdapter implements VisitFindPort, VisitListPort
```

---

## API

### Endpoints

| Método | Path | Status | Descrição |
|--------|------|--------|-----------|
| `POST` | `/api/v1/fields/{fieldId}/visits` | 201 | Cria visita (horaInicio automático) |
| `GET` | `/api/v1/fields/{fieldId}/visits` | 200 | Lista paginada de visitas do talhão |
| `GET` | `/api/v1/visits/{id}` | 200 | Detalhe de uma visita |
| `PUT` | `/api/v1/visits/{id}/finalize` | 200 | Finaliza visita (horaFim automático) |
| `PUT` | `/api/v1/visits/{id}` | 200 | Edita dados da visita |
| `DELETE` | `/api/v1/visits/{id}` | 204 | Soft delete |
| `POST` | `/api/v1/visits/{id}/photos` | 200 | Upload de foto para MinIO |

### DTOs

**`CreateVisitRequest`:**
```
@NotBlank title
@NotNull  date (LocalDate)
          diagnostico (String — opcional)
          atividades (String — opcional)
          diagnosticos (List<DiagnosticoItemRequest> — opcional)
          proximasEtapas (String — opcional)
```

**`DiagnosticoItemRequest`:**
```
@NotNull agrilibraryId (Long  — ID do item no catálogo AgriLibrary)
@NotBlank nivel        (String — "BAIXO", "MEDIO" ou "ALTO")
```

**`UpdateVisitRequest`:**
```
title, diagnostico, atividades,
diagnosticos (List<DiagnosticoItemRequest>),
proximasEtapas — todos opcionais
```

**`VisitResponse`:**
```
id, fieldId, cycleId, title, date,
horaInicio, horaFim,
diagnostico, atividades,
diagnosticos (List<DiagnosticoItemResponse>),
proximasEtapas,
fotos (List<String>),
usuarioId, status, createdAt, updatedAt
```

---

## messages.properties (adições)

```properties
visit.not-found=Visita técnica não encontrada
visit.not-found.detail=Nenhuma visita foi encontrada com o identificador informado.

visit.no-active-cycle=Nenhum ciclo ativo para este talhão
visit.no-active-cycle.detail=Só é possível registrar uma visita em talhões com ciclo ativo.

visit.already-finalized=Visita técnica já foi finalizada
visit.already-finalized.detail=Não é possível finalizar uma visita que já possui status FINALIZED.

visit.create-failed=Erro ao criar visita técnica
visit.create-failed.detail=Ocorreu um erro ao salvar a visita técnica.

visit.read-failed=Erro ao consultar visita técnica
visit.read-failed.detail=Ocorreu uma falha técnica ao buscar os dados da visita.

visit.update-failed=Erro ao atualizar visita técnica
visit.update-failed.detail=Não foi possível atualizar os dados da visita técnica.

visit.agrilibrary-item-not-found=Item do catálogo não encontrado
visit.agrilibrary-item-not-found.detail=Um ou mais itens de diagnóstico informados não foram encontrados na biblioteca agrícola.

visit.photo-upload-failed=Erro ao fazer upload da foto
visit.photo-upload-failed.detail=Não foi possível salvar a foto no servidor de armazenamento.
```

---

## Estrutura de pacotes

```
modules/visit/
  api/
    controller/VisitController.java
    dto/request/CreateVisitRequest.java
    dto/request/UpdateVisitRequest.java
    dto/request/DiagnosticoItemRequest.java
    dto/response/VisitResponse.java
    dto/response/DiagnosticoItemResponse.java
    mapper/VisitApiMapper.java
  application/
    exception/VisitBusinessException.java
    exception/VisitNotFoundException.java
    facade/VisitModuleFacade.java
    facade/VisitModuleFacadeImpl.java
    service/CreateVisitService.java
    service/FinalizeVisitService.java
    service/FindVisitService.java
    service/ListVisitsService.java
    service/UpdateVisitService.java
    service/DeleteVisitService.java
    service/UploadVisitPhotoService.java
  domain/
    dto/CreateVisitDomainRequest.java
    dto/UpdateVisitDomainRequest.java
    dto/FinalizeVisitDomainRequest.java
    dto/DiagnosticoItem.java
    entity/Visit.java
    enums/VisitStatus.java
    enums/VisitErrorCode.java
    port/VisitSavePort.java
    port/VisitFindPort.java
    port/VisitListPort.java
  infrastructure/
    repository/VisitRepository.java
    repository/entity/VisitJpaEntity.java
    repository/mapper/VisitPersistenceMapper.java
    repository/adapter/VisitPersistenceAdapter.java
    repository/adapter/VisitQueryAdapter.java
```

**Total: 29 artefatos**
