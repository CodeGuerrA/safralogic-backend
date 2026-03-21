package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@SuppressWarnings("unchecked")
@ExtendWith(MockitoExtension.class)
class UploadVisitPhotoServiceTest {

    @Mock
    private VisitFindPort findPort;
    @Mock
    private VisitSavePort savePort;
    @Mock
    private StorageUploadPort storageUploadPort;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private UploadVisitPhotoService service;

    @Test
    void should_upload_photo_and_append_objectKey_to_fotos() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", new byte[] { 1, 2, 3 });

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(storageUploadPort.upload(any(byte[].class), eq("image/jpeg"), anyString()))
                .thenReturn("fotos/21-03-2026-1.jpg");
        when(objectMapper.readValue(eq("[]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(new ArrayList<>());
        when(objectMapper.writeValueAsString(any())).thenReturn("[\"fotos/21-03-2026-1.jpg\"]");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(1L, file);

        assertThat(result.getFotos()).contains("fotos/21-03-2026-1.jpg");
        verify(storageUploadPort).upload(any(byte[].class), eq("image/jpeg"), anyString());
        verify(savePort).save(visit);
    }

    @Test
    void should_use_index_based_on_existing_fotos_count() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[\"fotos/21-03-2026-1.jpg\"]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto2.jpg", "image/jpeg", new byte[] { 1, 2, 3 });

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(storageUploadPort.upload(any(byte[].class), anyString(), anyString()))
                .thenReturn("fotos/21-03-2026-2.jpg");
        when(objectMapper.readValue(anyString(), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(new ArrayList<>(List.of("fotos/21-03-2026-1.jpg")));
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("[\"fotos/21-03-2026-1.jpg\",\"fotos/21-03-2026-2.jpg\"]");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(1L, file);

        assertThat(result.getFotos()).contains("fotos/21-03-2026-2.jpg");
        verify(storageUploadPort).upload(any(byte[].class), anyString(), anyString());
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        MultipartFile file = new MockMultipartFile("foto", new byte[] {});
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L, file));
    }
}
