package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

@ExtendWith(MockitoExtension.class)
class UpdateVisitServiceTest {

    @Mock
    private VisitFindPort findPort;
    @Mock
    private VisitSavePort savePort;
    @Mock
    private FindAgriLibraryPort agriLibraryPort;
    @Mock
    private MinioStorageService minioStorageService;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private UpdateVisitService service;

    private final String USER_ID = "user-uuid-123";

    @Test
    void should_update_all_fields() {
        Visit visit = Visit.builder().id(1L).title("Original").diagnostico("Old").build();
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "Updated", "New diag", "Atividades", "Proximas etapas", null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request, USER_ID);

        assertThat(result.getTitle()).isEqualTo("Updated");
        assertThat(result.getDiagnostico()).isEqualTo("New diag");
        assertThat(result.getAtividades()).isEqualTo("Atividades");
        assertThat(result.getProximasEtapas()).isEqualTo("Proximas etapas");
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(99L, null, null, null, null, null, null);
        assertThrows(VisitNotFoundException.class, () -> service.execute(request, USER_ID));
    }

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
                .thenReturn(new ArrayList<>(List.of("photo-a.jpg", "photo-b.jpg")));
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
    void should_not_touch_fotos_when_fotos_is_null_in_request() {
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
                .thenReturn(new ArrayList<>(List.of("photo-a.jpg")));
        when(minioStorageService.extractObjectKey("photo-a.jpg")).thenReturn("photo-a.jpg");
        when(objectMapper.writeValueAsString(List.of()))
                .thenReturn("[]");
        doThrow(new RuntimeException("MinIO down")).when(minioStorageService).delete("photo-a.jpg");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request, USER_ID);

        verify(savePort).save(any());
        assertThat(result.getFotos()).isEqualTo("[]");
    }

    @Test
    void should_throw_VisitBusinessException_when_visit_is_finalized() {
        Visit visit = Visit.builder().id(1L).title("V1").build();
        visit.finish(); // sets status = FINALIZED

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));

        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "Updated", "diag", "ativ", "prox", null, null);

        assertThrows(VisitBusinessException.class, () -> service.execute(request, USER_ID));
        verify(savePort, never()).save(any());
    }
}
