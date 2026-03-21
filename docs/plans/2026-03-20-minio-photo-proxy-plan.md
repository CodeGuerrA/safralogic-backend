# MinIO Photo Proxy + Photo Removal Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Make visit photos display in the frontend via a backend proxy and enable photo removal through the update endpoint.

**Architecture:** Backend proxy streams MinIO objects to the browser. Photos stored as objectKeys (not full URLs). Update endpoint diffs remaining photos and deletes removed ones from MinIO. Frontend constructs proxy URLs from objectKeys.

**Tech Stack:** Java 21, Spring Boot, MinIO SDK, MapStruct, Vanilla JS frontend

---

### Task 1: MinioStorageService — Add getObject, delete, extractObjectKey

**Files:**
- Modify: `src/main/java/com/safralogic/backend/shared/infrastructure/storage/MinioStorageService.java`

**Step 1: Add extractObjectKey method**

Add this method to `MinioStorageService`:

```java
/**
 * Extrai o objectKey de uma URL completa do MinIO ou retorna o valor se já for um objectKey.
 * Compatível com dados antigos que armazenam URLs completas.
 */
public String extractObjectKey(String value) {
    if (value == null || value.isBlank()) return value;
    if (value.contains("://")) {
        int lastSlash = value.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash < value.length() - 1) {
            return value.substring(lastSlash + 1);
        }
    }
    return value;
}
```

**Step 2: Add getObject method**

Add these imports and method:

```java
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;

/**
 * Busca um objeto do MinIO como InputStream.
 *
 * @param objectKey nome do arquivo no bucket
 * @return InputStream com o conteúdo do objeto
 */
public InputStream getObject(String objectKey) {
    try {
        log.debug("Buscando objeto do MinIO: {}", objectKey);
        return minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(minioProperties.bucketName())
                        .object(objectKey)
                        .build());
    } catch (Exception e) {
        log.error("Erro ao buscar objeto do MinIO: {}", objectKey, e);
        throw new RuntimeException("Falha ao buscar arquivo do MinIO: " + objectKey, e);
    }
}
```

**Step 3: Add delete method**

Add these imports and method:

```java
import io.minio.RemoveObjectArgs;

/**
 * Remove um objeto do MinIO.
 *
 * @param objectKey nome do arquivo no bucket
 */
public void delete(String objectKey) {
    try {
        log.info("Removendo objeto do MinIO: {}", objectKey);
        minioClient.removeObject(
                RemoveObjectArgs.builder()
                        .bucket(minioProperties.bucketName())
                        .object(objectKey)
                        .build());
        log.info("Objeto removido com sucesso: {}", objectKey);
    } catch (Exception e) {
        log.error("Erro ao remover objeto do MinIO: {}", objectKey, e);
        throw new RuntimeException("Falha ao remover arquivo do MinIO: " + objectKey, e);
    }
}
```

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/shared/infrastructure/storage/MinioStorageService.java
git commit -m "feat(minio): add getObject, delete and extractObjectKey to MinioStorageService"
```

---

### Task 2: VisitController — Add photo proxy endpoint

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java`

**Step 1: Add MinioStorageService dependency**

Add to the class fields (after existing fields):

```java
private final MinioStorageService minioStorageService;
```

Add import:

```java
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import java.io.InputStream;
```

**Step 2: Add proxy endpoint**

Add this method to `VisitController`:

```java
@GetMapping("/visits/photos/{objectKey:.+}")
@Operation(summary = "Proxy de foto", description = "Serve a foto da visita armazenada no MinIO. Endpoint público (sem autenticação).")
@ApiResponses({
        @ApiResponse(responseCode = "200", description = "Foto retornada"),
        @ApiResponse(responseCode = "404", description = "Foto não encontrada")
})
public ResponseEntity<InputStreamResource> getPhoto(
        @Parameter(description = "Chave do objeto no MinIO") @PathVariable String objectKey) {

    log.debug("Proxy de foto: objectKey={}", objectKey);
    try {
        InputStream stream = minioStorageService.getObject(objectKey);
        MediaType mediaType = determineMediaType(objectKey);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .body(new InputStreamResource(stream));
    } catch (Exception e) {
        log.warn("Foto não encontrada no MinIO: {}", objectKey);
        return ResponseEntity.notFound().build();
    }
}

private MediaType determineMediaType(String filename) {
    if (filename == null) return MediaType.APPLICATION_OCTET_STREAM;
    String lower = filename.toLowerCase();
    if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
    if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
    if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
    return MediaType.APPLICATION_OCTET_STREAM;
}
```

**Step 3: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java
git commit -m "feat(visit): add photo proxy endpoint GET /visits/photos/{objectKey}"
```

---

### Task 3: SecurityConfig — Allow proxy endpoint without auth

**Files:**
- Modify: `src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java`

**Step 1: Add proxy endpoint to permitAll**

In the `securityFilterChain` method, add `/api/v1/visits/photos/**` to the `.requestMatchers(...).permitAll()` block. Add it after the existing `/api/v1/test/minio/**` line:

```java
.requestMatchers(
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/swagger-ui.html",
        "/api/v1/auth/**",
        "/api/v1/test/minio/**",
        "/api/v1/visits/photos/**",
        "/actuator/health")
.permitAll()
```

**Step 2: Commit**

```bash
git add src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java
git commit -m "feat(security): allow public access to visit photo proxy endpoint"
```

---

### Task 4: UploadVisitPhotoService — Save objectKey instead of full URL

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoService.java`
- Modify: `src/test/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoServiceTest.java`

**Step 1: Simplify UploadVisitPhotoService**

Replace the entire `execute` method. The service no longer needs `MinioProperties` — it stores objectKeys, not URLs. Also simplify JSON handling:

```java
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
    private final ObjectMapper objectMapper;

    public Visit execute(Long visitId, MultipartFile file) {
        log.info("Upload de foto para visita: visitId={}", visitId);

        Visit visit = findPort.findById(visitId)
                .orElseThrow(() -> new VisitNotFoundException(visitId));

        String objectKey = minioStorageService.upload(file);

        try {
            String fotosJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> fotos = new ArrayList<>(
                    objectMapper.readValue(fotosJson, new TypeReference<List<String>>() {}));
            fotos.add(objectKey);
            visit.addFoto(objectMapper.writeValueAsString(fotos));
        } catch (Exception e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED,
                    "Erro ao atualizar lista de fotos da visita", e);
        }

        Visit saved = savePort.save(visit);
        log.info("Foto adicionada à visita: visitId={}, objectKey={}", visitId, objectKey);
        return saved;
    }
}
```

**Step 2: Update test**

Replace `UploadVisitPhotoServiceTest` entirely:

```java
package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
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
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

@ExtendWith(MockitoExtension.class)
class UploadVisitPhotoServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;
    @Mock private MinioStorageService minioStorageService;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private UploadVisitPhotoService service;

    @Test
    void should_upload_photo_and_append_objectKey_to_fotos() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", new byte[]{1, 2, 3});

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(minioStorageService.upload(file)).thenReturn("uuid-foto.jpg");
        when(objectMapper.readValue(eq("[]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(new ArrayList<>());
        when(objectMapper.writeValueAsString(any())).thenReturn("[\"uuid-foto.jpg\"]");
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

**Step 3: Run tests**

Run: `./mvnw test -pl . -Dtest=UploadVisitPhotoServiceTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS

**Step 4: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoService.java
git add src/test/java/com/safralogic/backend/modules/visit/application/service/UploadVisitPhotoServiceTest.java
git commit -m "refactor(visit): store objectKey instead of full URL in UploadVisitPhotoService"
```

---

### Task 5: DTOs — Add fotos to UpdateVisitRequest and UpdateVisitDomainRequest

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/api/dto/request/UpdateVisitRequest.java`
- Modify: `src/main/java/com/safralogic/backend/modules/visit/domain/dto/UpdateVisitDomainRequest.java`

**Step 1: Add fotos to UpdateVisitRequest**

Replace the file with:

```java
package com.safralogic.backend.modules.visit.api.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para atualização de uma visita técnica (full update)")
public record UpdateVisitRequest(

                @NotBlank(message = "O título é obrigatório") @Schema(description = "Novo título da visita") String title,

                @NotBlank(message = "O diagnóstico é obrigatório") @Schema(description = "Diagnóstico geral atualizado") String diagnostico,

                @NotBlank(message = "As atividades são obrigatórias") @Schema(description = "Atividades realizadas") String atividades,

                @NotBlank(message = "As recomendações técnicas são obrigatórias") @Schema(description = "Recomendações técnicas atualizadas") String proximasEtapas,

                @Schema(description = "Itens diagnósticos observados na visita (praga/doença + severidade)") List<DiagnosticItemRequest> diagnosticItems,

                @Schema(description = "ObjectKeys das fotos que permanecem na visita (fotos ausentes serão removidas do MinIO)") List<String> fotos) {
}
```

**Step 2: Add fotos to UpdateVisitDomainRequest**

Replace the file with:

```java
package com.safralogic.backend.modules.visit.domain.dto;

import java.util.List;

public record UpdateVisitDomainRequest(
        Long id,
        String title,
        String diagnostico,
        String atividades,
        String proximasEtapas,
        List<DiagnosticItemDomainRequest> diagnosticItems,
        List<String> fotos
) {}
```

**Step 3: Fix VisitController to pass fotos**

In `VisitController.updateVisit()`, update the `UpdateVisitDomainRequest` constructor call to include fotos:

```java
UpdateVisitDomainRequest domainRequest = new UpdateVisitDomainRequest(
        id, request.title(), request.diagnostico(),
        request.atividades(), request.proximasEtapas(),
        mapper.toDomainRequests(request.diagnosticItems()),
        request.fotos());
```

**Step 4: Fix all compilation errors from record change**

Update `UpdateVisitServiceTest` — fix the constructor calls to include the new `fotos` parameter (pass `null` for existing tests):

In `should_update_all_fields`:
```java
UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
        1L, "Updated", "New diag", "Atividades", "Proximas etapas", null, null);
```

In `should_throw_VisitNotFoundException_when_not_found`:
```java
UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(99L, null, null, null, null, null, null);
```

Update `VisitModuleFacadeImplTest` — fix any `UpdateVisitDomainRequest` constructors to include fotos (add `null` as last argument).

**Step 5: Run tests**

Run: `./mvnw test -Dsurefire.failIfNoSpecifiedTests=false`
Expected: All tests PASS

**Step 6: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/dto/request/UpdateVisitRequest.java
git add src/main/java/com/safralogic/backend/modules/visit/domain/dto/UpdateVisitDomainRequest.java
git add src/main/java/com/safralogic/backend/modules/visit/api/controller/VisitController.java
git add src/test/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitServiceTest.java
git add src/test/java/com/safralogic/backend/modules/visit/application/facade/VisitModuleFacadeImplTest.java
git commit -m "feat(visit): add fotos field to UpdateVisitRequest and UpdateVisitDomainRequest"
```

---

### Task 6: UpdateVisitService — Add photo diff and delete logic

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java`
- Modify: `src/test/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitServiceTest.java`

**Step 1: Write failing tests for photo removal**

Add to `UpdateVisitServiceTest`:

```java
@Mock
private MinioStorageService minioStorageService;
@Mock
private ObjectMapper objectMapper;
```

Add these test methods:

```java
@Test
void should_remove_deleted_photos_from_minio_and_update_fotos() throws Exception {
    Visit visit = Visit.builder().id(1L).title("V1")
            .fotos("[\"photo-a.jpg\",\"photo-b.jpg\"]").build();
    UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
            1L, "V1", "diag", "ativ", "prox", null,
            List.of("photo-a.jpg"));

    when(findPort.findById(1L)).thenReturn(Optional.of(visit));
    when(objectMapper.readValue(eq("[\"photo-a.jpg\",\"photo-b.jpg\"]"),
            any(com.fasterxml.jackson.core.type.TypeReference.class)))
            .thenReturn(new java.util.ArrayList<>(List.of("photo-a.jpg", "photo-b.jpg")));
    when(minioStorageService.extractObjectKey("photo-a.jpg")).thenReturn("photo-a.jpg");
    when(minioStorageService.extractObjectKey("photo-b.jpg")).thenReturn("photo-b.jpg");
    when(objectMapper.writeValueAsString(List.of("photo-a.jpg")))
            .thenReturn("[\"photo-a.jpg\"]");
    when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Visit result = service.execute(request, USER_ID);

    verify(minioStorageService).delete("photo-b.jpg");
    verify(minioStorageService, never()).delete("photo-a.jpg");
    assertThat(result.getFotos()).isEqualTo("[\"photo-a.jpg\"]");
}

@Test
void should_not_touch_fotos_when_fotos_is_null_in_request() throws Exception {
    Visit visit = Visit.builder().id(1L).title("V1")
            .fotos("[\"photo-a.jpg\"]").build();
    UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
            1L, "V1", "diag", "ativ", "prox", null, null);

    when(findPort.findById(1L)).thenReturn(Optional.of(visit));
    when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Visit result = service.execute(request, USER_ID);

    verify(minioStorageService, never()).delete(any());
    assertThat(result.getFotos()).isEqualTo("[\"photo-a.jpg\"]");
}

@Test
void should_log_warning_and_continue_when_minio_delete_fails() throws Exception {
    Visit visit = Visit.builder().id(1L).title("V1")
            .fotos("[\"photo-a.jpg\"]").build();
    UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
            1L, "V1", "diag", "ativ", "prox", null,
            List.of());

    when(findPort.findById(1L)).thenReturn(Optional.of(visit));
    when(objectMapper.readValue(eq("[\"photo-a.jpg\"]"),
            any(com.fasterxml.jackson.core.type.TypeReference.class)))
            .thenReturn(new java.util.ArrayList<>(List.of("photo-a.jpg")));
    when(minioStorageService.extractObjectKey("photo-a.jpg")).thenReturn("photo-a.jpg");
    when(objectMapper.writeValueAsString(List.of()))
            .thenReturn("[]");
    doThrow(new RuntimeException("MinIO down")).when(minioStorageService).delete("photo-a.jpg");
    when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Visit result = service.execute(request, USER_ID);

    verify(savePort).save(any());
    assertThat(result.getFotos()).isEqualTo("[]");
}
```

Add these imports to the test file:

```java
import java.util.List;
import static org.mockito.Mockito.doThrow;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;
```

**Step 2: Run tests to verify they fail**

Run: `./mvnw test -Dtest=UpdateVisitServiceTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL (MinioStorageService and ObjectMapper not injected, photo logic not implemented)

**Step 3: Implement photo diff logic in UpdateVisitService**

Replace `UpdateVisitService` entirely:

```java
package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final FindAgriLibraryPort agriLibraryPort;
    private final MinioStorageService minioStorageService;
    private final ObjectMapper objectMapper;

    public Visit execute(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = findPort.findById(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        visit.update(
                request.title(),
                request.diagnostico(),
                request.atividades(),
                request.proximasEtapas());

        if (request.diagnosticItems() != null) {
            Set<VisitDiagnosticItem> newItems = new HashSet<>();
            request.diagnosticItems().forEach(item ->
                    agriLibraryPort.findByNameAndUserId(item.name(), usuarioId)
                            .map(library -> VisitDiagnosticItem.builder()
                                    .agriLibrary(library)
                                    .nivel(item.nivel())
                                    .build())
                            .ifPresent(newItems::add));
            visit.setDiagnosticItems(newItems);
        }

        if (request.fotos() != null) {
            updateFotos(visit, request.fotos());
        }

        Visit saved = savePort.save(visit);
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }

    private void updateFotos(Visit visit, List<String> remainingKeys) {
        try {
            String currentJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> currentKeys = objectMapper.readValue(currentJson,
                    new TypeReference<List<String>>() {});

            // Normaliza objectKeys atuais (compatibilidade com URLs antigas)
            List<String> normalizedCurrentKeys = currentKeys.stream()
                    .map(minioStorageService::extractObjectKey)
                    .toList();

            // Identifica fotos removidas
            Set<String> remainingSet = new HashSet<>(remainingKeys);
            List<String> removedKeys = normalizedCurrentKeys.stream()
                    .filter(key -> !remainingSet.contains(key))
                    .toList();

            // Atualiza DB primeiro (fonte de verdade)
            String newJson = objectMapper.writeValueAsString(remainingKeys);
            visit.addFoto(newJson);

            // Deleta do MinIO (best-effort)
            for (String key : removedKeys) {
                try {
                    minioStorageService.delete(key);
                    log.info("Foto removida do MinIO: {}", key);
                } catch (Exception e) {
                    log.warn("Falha ao remover foto do MinIO (objeto órfão): {}", key, e);
                }
            }
        } catch (Exception e) {
            log.error("Erro ao processar atualização de fotos", e);
        }
    }
}
```

**Step 4: Run tests to verify they pass**

Run: `./mvnw test -Dtest=UpdateVisitServiceTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: ALL PASS

**Step 5: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitService.java
git add src/test/java/com/safralogic/backend/modules/visit/application/service/UpdateVisitServiceTest.java
git commit -m "feat(visit): add photo removal via update with MinIO cleanup"
```

---

### Task 7: VisitApiMapper — Normalize objectKeys for backward compatibility

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/visit/api/mapper/VisitApiMapper.java`

**Step 1: Update jsonToFotoList to extract objectKeys from old URLs**

The mapper should normalize old full URLs to objectKeys. Replace `jsonToFotoList`:

```java
@Named("jsonToFotoList")
protected List<String> jsonToFotoList(String json) {
    if (json == null || json.isBlank())
        return Collections.emptyList();
    try {
        List<String> raw = objectMapper.readValue(json, new TypeReference<List<String>>() {});
        return raw.stream()
                .map(this::extractObjectKey)
                .toList();
    } catch (Exception e) {
        return Collections.emptyList();
    }
}

private String extractObjectKey(String value) {
    if (value != null && value.contains("://")) {
        int lastSlash = value.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash < value.length() - 1) {
            return value.substring(lastSlash + 1);
        }
    }
    return value;
}
```

**Step 2: Commit**

```bash
git add src/main/java/com/safralogic/backend/modules/visit/api/mapper/VisitApiMapper.java
git commit -m "refactor(visit): normalize fotos to objectKeys in VisitApiMapper for backward compat"
```

---

### Task 8: Frontend — Update visit-service.js

**Files:**
- Modify: `/home/carlos-garcia/safralogic-frontend-main/js/services/api-client.js`
- Modify: `/home/carlos-garcia/safralogic-frontend-main/js/services/modules/visit-service.js`

**Step 1: Add getBaseUrl to ApiClient**

In `api-client.js`, add this method to the `return` block (before the closing `};`), after the `configure` method:

```javascript
/** Retorna a URL base configurada */
getBaseUrl: function() {
    return config.BASE_URL;
}
```

**Step 2: Update mapFromBackend in visit-service.js**

Replace the `fotos` mapping in `mapFromBackend` (lines 52-56) with:

```javascript
fotos: Array.isArray(visit.fotos)
    ? visit.fotos.map(function(key) {
        return {
            id: key,
            dataUrl: ApiClient.getBaseUrl() + '/visits/photos/' + encodeURIComponent(key),
            fileName: key.replace(/^[0-9a-f-]+-/, '') || 'foto.jpg',
            mimeType: 'image/jpeg',
            sizeBytes: 0,
            createdAt: visit.createdAt || '',
            fieldName: ''
        };
    })
    : [],
```

**Step 3: Update mapUpdateToBackend in visit-service.js**

Replace `mapUpdateToBackend` function (lines 84-92) with:

```javascript
/** Monta o body de update (inclui fotos remanescentes para sincronizar remoções) */
function mapUpdateToBackend(data) {
    var result = {
        title: data.title,
        diagnostico: data.diagnostico || '',
        atividades: data.atividades || '',
        proximasEtapas: data.proximasEtapas || '',
        diagnosticItems: extractDiagnosticItems(data.diagnosticos)
    };
    if (data.fotos !== undefined) {
        result.fotos = extractRemainingFotoKeys(data.fotos);
    }
    return result;
}

/** Extrai objectKeys das fotos existentes (sem rawFile = já estão no MinIO) */
function extractRemainingFotoKeys(fotos) {
    if (!Array.isArray(fotos)) return [];
    return fotos
        .filter(function(p) { return !p.rawFile; })
        .map(function(p) { return p.id; });
}
```

**Step 4: Commit**

```bash
cd /home/carlos-garcia/safralogic-frontend-main
git add js/services/api-client.js js/services/modules/visit-service.js
git commit -m "feat(visit): use proxy URLs for photos and send remaining fotos on update"
```

---

### Task 9: Frontend — Pass draftVisitPhotos in save handler

**Files:**
- Modify: `/home/carlos-garcia/safralogic-frontend-main/js/pages/field-detail-visits.js`

**Step 1: Pass fotos in the save data**

In the save handler (around line 904-911), update the `data` object to include `fotos`:

Replace:
```javascript
var data = {
    title: title,
    date: date,
    diagnostico: document.getElementById('visitDiagnostico').value.trim(),
    atividades: document.getElementById('visitActivities').value.trim(),
    diagnosticos: selectedDiagnostics.slice(),
    proximasEtapas: document.getElementById('visitNextSteps').value.trim()
};
```

With:
```javascript
var data = {
    title: title,
    date: date,
    diagnostico: document.getElementById('visitDiagnostico').value.trim(),
    atividades: document.getElementById('visitActivities').value.trim(),
    diagnosticos: selectedDiagnostics.slice(),
    proximasEtapas: document.getElementById('visitNextSteps').value.trim(),
    fotos: draftVisitPhotos.slice()
};
```

**Step 2: Commit**

```bash
cd /home/carlos-garcia/safralogic-frontend-main
git add js/pages/field-detail-visits.js
git commit -m "feat(visit): include fotos in update payload for photo removal sync"
```

---

### Task 10: Run all tests and verify

**Step 1: Run backend tests**

```bash
cd /home/carlos-garcia/safra-logic-backend
./mvnw test -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: ALL PASS

**Step 2: Verify compilation**

```bash
./mvnw compile
```

Expected: BUILD SUCCESS

**Step 3: Final commit (if any fixes needed)**

Only if test/compilation fixes were required.
