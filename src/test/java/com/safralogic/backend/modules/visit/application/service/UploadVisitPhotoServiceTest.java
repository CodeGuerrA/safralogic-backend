package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.application.util.VisitPhotoList;
import com.safralogic.backend.modules.visit.application.validator.VisitPhotoValidator;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

/** Usa o JSON real da lista de fotos: o que se prova é a lista gravada, não a chamada de um mock. */
@ExtendWith(MockitoExtension.class)
class UploadVisitPhotoServiceTest {

    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F' };

    @Mock
    private VisitFindPort findPort;
    @Mock
    private VisitSavePort savePort;
    @Mock
    private StorageUploadPort storageUploadPort;

    private UploadVisitPhotoService service;

    @BeforeEach
    void setUp() {
        service = new UploadVisitPhotoService(findPort, savePort, storageUploadPort, new VisitPhotoValidator());
    }

    @Test
    void should_save_the_uploaded_object_key_as_the_only_photo_of_an_empty_visit() {
        Visit visit = Visit.builder().id(1L).photos("[]").build();
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(1L, new MockMultipartFile("foto", "foto.jpg", "image/jpeg", JPEG));

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storageUploadPort).upload(any(byte[].class), eq("image/jpeg"), key.capture());
        assertThat(VisitPhotoList.stored(result.getPhotos())).containsExactly(key.getValue());
    }

    @Test
    void should_append_the_new_key_after_the_photos_the_visit_already_has() {
        Visit visit = Visit.builder().id(1L).photos("[\"fotos/21-03-2026-1.jpg\"]").build();
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(1L, new MockMultipartFile("foto", "foto2.jpg", "image/jpeg", JPEG));

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storageUploadPort).upload(any(byte[].class), anyString(), key.capture());
        assertThat(VisitPhotoList.stored(result.getPhotos()))
                .containsExactly("fotos/21-03-2026-1.jpg", key.getValue());
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        MultipartFile file = new MockMultipartFile("foto", new byte[] {});
        when(findPort.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L, file));
    }

    @Test
    void should_reject_a_file_that_is_not_an_image_even_declared_as_image_jpeg() {
        Visit visit = Visit.builder().id(1L).photos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg",
                "<html></html>".getBytes(StandardCharsets.UTF_8));
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));

        assertThrows(VisitBusinessException.class, () -> service.execute(1L, file));

        verify(storageUploadPort, never()).upload(any(byte[].class), anyString(), anyString());
        verify(savePort, never()).save(any());
    }

    @Test
    void should_name_and_type_the_stored_object_by_the_detected_format_not_by_the_client() {
        Visit visit = Visit.builder().id(1L).photos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.html", "text/html", JPEG);
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute(1L, file);

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storageUploadPort).upload(any(byte[].class), eq("image/jpeg"), key.capture());
        assertThat(key.getValue()).endsWith(".jpg");
    }

    @Test
    void should_refuse_the_upload_without_touching_the_storage_when_the_stored_list_is_unreadable() {
        Visit visit = Visit.builder().id(1L).photos("{not a list").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", JPEG);
        when(findPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));

        VisitBusinessException refusal = assertThrows(VisitBusinessException.class, () -> service.execute(1L, file));

        assertThat(refusal.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED);
        verify(storageUploadPort, never()).upload(any(byte[].class), anyString(), anyString());
        verify(savePort, never()).save(any());
        assertThat(visit.getPhotos()).isEqualTo("{not a list");
    }
}
