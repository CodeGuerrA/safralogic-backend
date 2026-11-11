package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.application.validator.VisitPhotoValidator;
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

    @Spy
    private VisitPhotoValidator photoValidator = new VisitPhotoValidator();

    @InjectMocks
    private UploadVisitPhotoService service;

    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F' };

    @Test
    void should_upload_photo_and_append_objectKey_to_fotos() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", JPEG);

        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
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
        MultipartFile file = new MockMultipartFile("foto", "foto2.jpg", "image/jpeg", JPEG);

        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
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
        when(findPort.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L, file));
    }

    @Test
    void should_reject_a_file_that_is_not_an_image_even_declared_as_image_jpeg() {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg",
                "<html></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));

        assertThrows(VisitBusinessException.class, () -> service.execute(1L, file));

        verify(storageUploadPort, never()).upload(any(byte[].class), anyString(), anyString());
        verify(savePort, never()).save(any());
    }

    @Test
    void should_name_and_type_the_stored_object_by_the_detected_format_not_by_the_client() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.html", "text/html", JPEG);
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(objectMapper.readValue(eq("[]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(new ArrayList<>());
        when(objectMapper.writeValueAsString(any())).thenReturn("[]");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute(1L, file);

        org.mockito.ArgumentCaptor<String> key = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(storageUploadPort).upload(any(byte[].class), eq("image/jpeg"), key.capture());
        assertThat(key.getValue()).endsWith(".jpg");
    }
}
